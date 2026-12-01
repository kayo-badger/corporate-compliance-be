from django.contrib.auth.password_validation import validate_password
from django.db import connection, transaction
from django.utils import timezone
from django.utils.text import slugify
from rest_framework import serializers
from rest_framework.exceptions import AuthenticationFailed
from rest_framework_simplejwt.serializers import TokenRefreshSerializer
from rest_framework_simplejwt.tokens import RefreshToken

from src.libs.corporate import AUDIT_FIELDS, CorporateSerializer

# Project Imports
from src.libs.get_context import get_user_by_context
from src.libs.permissions import get_permissions_for_user, is_student_account
from src.user.constants import ADMIN_ONLY_PERMISSIONS, SYSTEM_USER_ROLE
from src.user.models import Permission, PermissionCategory, User, UserRole


class UserRoleBriefSerializer(serializers.ModelSerializer):
    """Role as it appears inside a user payload."""

    class Meta:
        model = UserRole
        fields = ("id", "name", "codename")


def lock_assignable_roles(roles):
    """Serialize assignment with role deactivation/archival in the same schema."""
    current = {
        role.pk: role
        for role in UserRole.objects.select_for_update()
        .filter(pk__in=[role.pk for role in roles])
        .order_by("id")
    }
    if len(current) != len(roles) or any(
        not role.is_active or role.is_archived or role.is_system_managed
        for role in current.values()
    ):
        raise serializers.ValidationError(
            {"roles": "Select active, assignable roles in this workspace."}
        )
    return [current[role.pk] for role in roles]


def build_user_payload(user: User) -> dict:
    """
    The single shape the frontend reads a signed-in user from.

    Login and `account/me` both return this, so the client has one parser and
    one source of truth for what the user may do.
    """
    student_account = is_student_account(user)
    roles = user.roles.filter(is_active=True, is_archived=False)
    if student_account:
        roles = roles.filter(codename="STUDENT")
    return {
        "id": user.id,
        "uuid": str(user.uuid),
        "username": user.username,
        "full_name": user.full_name or user.username,
        "first_name": user.first_name,
        "middle_name": user.middle_name,
        "last_name": user.last_name,
        "email": user.email,
        "phone_no": user.phone_no,
        "alternate_phone_no": user.alternate_phone_no,
        "photo": user.photo.url if user.photo else None,
        "is_active": user.is_active,
        "date_joined": user.date_joined,
        "last_login": user.last_login,
        "is_superuser": user.is_superuser and not student_account,
        "must_change_password": user.must_change_password,
        "roles": UserRoleBriefSerializer(roles, many=True).data,
        "permissions": get_permissions_for_user(user),
    }


# Authentication
# ------------------------------------------------------------------------------------


class UserLoginSerializer(serializers.Serializer):
    """Accepts a username or an email address in `persona`."""

    persona = serializers.CharField(required=True)
    password = serializers.CharField(required=True, write_only=True, trim_whitespace=False)

    def validate(self, attrs):
        persona = attrs.get("persona").strip()
        password = attrs.get("password")

        user = self.get_user(persona)

        if not user:
            # Match the password-hashing work of a failed existing-account login.
            User().set_password(password)
            raise serializers.ValidationError({"persona": "Invalid credentials."})

        # Serialize a first sign-in against account editing and deactivation.
        # This makes last_login a reliable lifecycle boundary rather than a
        # best-effort timestamp that can race an administrator's PATCH.
        with transaction.atomic():
            user = User.objects.select_for_update().get(pk=user.pk)
            self.check_password(user, password)
            self.check_user_status(user)

            tokens = user.tokens
            user.last_login = timezone.now()
            user.save(update_fields=["last_login"])

            return {
                "message": "Logged in successfully.",
                "tokens": tokens,
                **build_user_payload(user),
            }

    def get_user(self, persona):
        return User.objects.find_by_persona(persona)

    def check_password(self, user, password):
        if not user.check_password(password):
            raise serializers.ValidationError({"persona": "Invalid credentials."})

    def check_user_status(self, user):
        if not user.is_active:
            raise serializers.ValidationError(
                {"persona": "This account is disabled. Contact your administrator."}
            )
        if is_student_account(user):
            raise serializers.ValidationError(
                {"persona": "Student accounts cannot access corporate workspaces."}
            )


class UserTokenRefreshSerializer(TokenRefreshSerializer):
    """Re-evaluate live account policy before extending a session."""

    def validate(self, attrs):
        refresh = self.token_class(attrs["refresh"])
        if refresh.get("tenant_schema") != connection.schema_name:
            raise AuthenticationFailed("This session belongs to a different workspace.")
        user = User.objects.filter(pk=refresh["user_id"], is_archived=False).first()
        if user is None or not user.is_active:
            raise AuthenticationFailed("This account is no longer active.")
        if is_student_account(user):
            raise AuthenticationFailed("Student accounts cannot access corporate workspaces.")
        return super().validate(attrs)


class UserLogoutSerializer(serializers.Serializer):
    """Blacklists the refresh token so it cannot be exchanged again."""

    refresh = serializers.CharField(
        write_only=True,
        required=True,
        error_messages={"required": "Refresh token is required."},
    )

    def validate_refresh(self, value):
        try:
            token = RefreshToken(value)
        except Exception as err:
            raise serializers.ValidationError("Invalid refresh token.") from err
        if token.get("tenant_schema") != connection.schema_name or str(token.get("user_id")) != str(
            self.context["request"].user.pk
        ):
            raise serializers.ValidationError("Refresh token does not belong to this account.")
        return value

    def create(self, validated_data):
        RefreshToken(validated_data["refresh"]).blacklist()
        return validated_data


class ChangePasswordSerializer(serializers.Serializer):
    current_password = serializers.CharField(write_only=True, required=True, trim_whitespace=False)
    new_password = serializers.CharField(write_only=True, required=True, trim_whitespace=False)

    def validate_current_password(self, value):
        user = get_user_by_context(self.context)
        if not user.check_password(value):
            raise serializers.ValidationError("Current password is incorrect.")
        return value

    def validate_new_password(self, value):
        validate_password(value, user=get_user_by_context(self.context))
        return value

    def validate(self, attrs):
        if attrs["current_password"] == attrs["new_password"]:
            raise serializers.ValidationError(
                {"new_password": "The new password must differ from the current one."}
            )
        return attrs

    def create(self, validated_data):
        user = get_user_by_context(self.context)
        user.set_password(validated_data["new_password"])
        user.must_change_password = False
        user.save(update_fields=["password", "must_change_password"])
        return validated_data


class PasswordResetRequestSerializer(serializers.Serializer):
    persona = serializers.CharField(required=True, max_length=254)


class PasswordResetVerifySerializer(serializers.Serializer):
    persona = serializers.CharField(required=True, max_length=254)
    code = serializers.RegexField(
        regex=r"^\d{6}$",
        required=True,
        error_messages={"invalid": "Enter the six-digit verification code."},
    )


class PasswordResetConfirmSerializer(serializers.Serializer):
    reset_token = serializers.CharField(required=True, write_only=True)
    new_password = serializers.CharField(required=True, write_only=True, trim_whitespace=False)


# Current user
# ------------------------------------------------------------------------------------


class UserNameValidationMixin:
    def validate(self, attrs):
        candidate = User(
            **{
                name: attrs.get(name, getattr(self.instance, name, ""))
                for name in ("first_name", "middle_name", "last_name")
            }
        )
        candidate.compose_full_name()
        return super().validate(attrs)


class CurrentUserPatchSerializer(UserNameValidationMixin, serializers.ModelSerializer):
    """What a signed-in user may change about themselves — never their roles."""

    class Meta:
        model = User
        fields = (
            "first_name",
            "middle_name",
            "last_name",
            "phone_no",
            "alternate_phone_no",
            "photo",
        )

    def validate(self, attrs):
        unsupported = set(self.initial_data) - self.fields.keys()
        if unsupported:
            raise serializers.ValidationError(
                dict.fromkeys(unsupported, "This profile field cannot be edited.")
            )
        return super().validate(attrs)

    def update(self, instance, validated_data):
        for field, value in validated_data.items():
            setattr(instance, field, value)

        if validated_data.keys() & {"first_name", "middle_name", "last_name"}:
            instance.full_name = instance.compose_full_name()
        instance.save()
        return instance

    def to_representation(self, instance):
        return {"message": "Profile updated successfully.", "id": instance.id}


# User management
# ------------------------------------------------------------------------------------


class StaffDirectorySerializer(serializers.ModelSerializer):
    class Meta:
        model = User
        fields = ("id", "username", "first_name", "middle_name", "last_name", "full_name", "email")


class UserListSerializer(serializers.ModelSerializer):
    roles = UserRoleBriefSerializer(many=True, read_only=True)

    class Meta:
        model = User
        fields = (
            "id",
            "uuid",
            "username",
            "first_name",
            "middle_name",
            "last_name",
            "full_name",
            "email",
            "phone_no",
            "alternate_phone_no",
            "photo",
            "is_active",
            "is_superuser",
            "roles",
            "date_joined",
            "last_login",
        )


class UserRetrieveSerializer(serializers.ModelSerializer):
    roles = UserRoleBriefSerializer(many=True, read_only=True)
    permissions = serializers.SerializerMethodField()

    class Meta:
        model = User
        fields = (
            "id",
            "uuid",
            "username",
            "first_name",
            "middle_name",
            "last_name",
            "full_name",
            "email",
            "phone_no",
            "alternate_phone_no",
            "photo",
            "is_active",
            "is_superuser",
            "roles",
            "permissions",
            "date_joined",
            "last_login",
        )

    def get_permissions(self, obj) -> list[str]:
        return get_permissions_for_user(obj)


class UserCreateSerializer(UserNameValidationMixin, serializers.ModelSerializer):
    password = serializers.CharField(write_only=True, required=True, trim_whitespace=False)
    roles = serializers.PrimaryKeyRelatedField(
        queryset=UserRole.objects.filter(
            is_active=True,
            is_archived=False,
            is_system_managed=False,
        ),
        many=True,
        required=False,
    )

    class Meta:
        model = User
        fields = (
            "username",
            "email",
            "password",
            "first_name",
            "middle_name",
            "last_name",
            "phone_no",
            "alternate_phone_no",
            "roles",
        )

    def validate_password(self, value):
        validate_password(value)
        return value

    def validate_email(self, value):
        if User.objects.filter(email__iexact=value, is_archived=False).exists():
            raise serializers.ValidationError("A user with that email already exists.")
        return value

    @transaction.atomic
    def create(self, validated_data):
        roles = validated_data.pop("roles", [])
        roles = lock_assignable_roles(roles)
        password = validated_data.pop("password")

        user = User.objects.create_user(
            **validated_data,
            password=password,
            must_change_password=True,
            created_by=get_user_by_context(self.context),
        )
        user.full_name = user.compose_full_name()
        user.save(update_fields=["full_name"])

        # SYSTEM-USER marks an internal account. It is attached here rather
        # than chosen, so no caller can create a login without it.
        system_role = UserRole.objects.filter(codename=SYSTEM_USER_ROLE).first()
        user.roles.set([*roles, *([system_role] if system_role else [])])

        return user

    def to_representation(self, instance):
        return {"message": "User created successfully.", "id": instance.id}


class UserPatchSerializer(UserNameValidationMixin, serializers.ModelSerializer):
    password = serializers.CharField(
        write_only=True, required=False, allow_blank=False, trim_whitespace=False
    )
    roles = serializers.PrimaryKeyRelatedField(
        queryset=UserRole.objects.filter(
            is_active=True,
            is_archived=False,
            is_system_managed=False,
        ),
        many=True,
        required=False,
    )

    class Meta:
        model = User
        fields = (
            "username",
            "first_name",
            "middle_name",
            "last_name",
            "email",
            "phone_no",
            "alternate_phone_no",
            "photo",
            "password",
            "is_active",
            "roles",
        )

    def validate_password(self, value):
        validate_password(value, user=self.instance)
        return value

    def validate_email(self, value):
        duplicate = (
            User.objects.filter(email__iexact=value, is_archived=False)
            .exclude(pk=self.instance.pk)
            .exists()
        )
        if duplicate:
            raise serializers.ValidationError("A user with that email already exists.")
        return value

    def validate(self, attrs):
        self._validate_account_change(self.instance, attrs)
        return super().validate(attrs)

    def _validate_account_change(self, instance, attrs):
        if instance.is_superuser:
            if "roles" in attrs:
                raise serializers.ValidationError(
                    {"roles": "A superuser's roles cannot be changed."}
                )
            if "is_active" in attrs and attrs["is_active"] != instance.is_active:
                raise serializers.ValidationError(
                    {"is_active": "A superuser's status cannot be changed here."}
                )

        request = self.context.get("request")
        if (
            request
            and request.user.pk == instance.pk
            and "is_active" in attrs
            and attrs["is_active"] != instance.is_active
        ):
            raise serializers.ValidationError(
                {"is_active": "You cannot change your own account status."}
            )

        if instance.last_login is not None and "password" in attrs:
            raise serializers.ValidationError(
                {"password": "Use the password recovery flow for this account."}
            )

    @transaction.atomic
    def update(self, instance, validated_data):
        instance = User.objects.select_for_update().get(pk=instance.pk)
        self._validate_account_change(instance, validated_data)

        roles = validated_data.pop("roles", None)
        if roles is not None:
            roles = lock_assignable_roles(roles)
        password = validated_data.pop("password", None)

        for field, value in validated_data.items():
            setattr(instance, field, value)

        if validated_data.keys() & {"first_name", "middle_name", "last_name"}:
            instance.full_name = instance.compose_full_name()
        if password is not None:
            instance.set_temporary_password(password)
        instance.save()

        if roles is not None:
            # Internal roles are not on offer in the picker, so a save that
            # omits them must not remove them.
            internal = instance.roles.filter(is_system_managed=True)
            instance.roles.set([*roles, *internal])

        return instance

    def to_representation(self, instance):
        return {"message": "User updated successfully.", "id": instance.id}


# Roles and permissions
# ------------------------------------------------------------------------------------


class PermissionBriefSerializer(serializers.ModelSerializer):
    class Meta:
        model = Permission
        fields = ("id", "name", "codename")


class UserRoleListSerializer(serializers.ModelSerializer):
    permissions = PermissionBriefSerializer(many=True, read_only=True)

    class Meta:
        model = UserRole
        fields = (
            *AUDIT_FIELDS,
            "name",
            "codename",
            "is_system_managed",
            "is_active",
            "permissions",
        )

    def to_representation(self, instance):
        data = super().to_representation(instance)
        if not instance.is_system_managed:
            data["permissions"] = [
                p for p in data["permissions"] if p["codename"] not in ADMIN_ONLY_PERMISSIONS
            ]
        return data


class UserRoleWriteSerializer(CorporateSerializer):
    """Custom roles choose capabilities from the fixed permission catalogue."""

    codename = serializers.CharField(max_length=50, required=False)
    permissions = PermissionBriefSerializer(many=True, read_only=True)
    permission_ids = serializers.PrimaryKeyRelatedField(
        source="permissions",
        many=True,
        required=False,
        write_only=True,
        queryset=Permission.objects.filter(
            is_active=True,
            permission_category__is_active=True,
            permission_category__main_module__is_active=True,
        ).exclude(codename__in=ADMIN_ONLY_PERMISSIONS),
    )

    class Meta:
        model = UserRole
        fields = (*UserRoleListSerializer.Meta.fields, "permission_ids")
        read_only_fields = (*AUDIT_FIELDS, "is_system_managed")
        validators = ()

    def validate_permission_ids(self, value):
        if len({permission.pk for permission in value}) != len(value):
            raise serializers.ValidationError("Each permission must appear once.")
        user = self.context["request"].user
        if not user.is_superuser:
            allowed = set(get_permissions_for_user(user))
            if any(permission.codename not in allowed for permission in value):
                raise serializers.ValidationError(
                    "You can only grant permissions you hold yourself."
                )
        return value

    def validate(self, attrs):
        if self.instance and self.instance.is_system_managed:
            raise serializers.ValidationError({"detail": "Internal roles cannot be edited."})
        if not self.instance and "codename" not in attrs:
            code = slugify(attrs.get("name", "")).replace("-", "_").upper()
            if not code or not code[0].isalpha():
                code = "ROLE_" + code
            attrs["codename"] = code[:50]
        if "codename" in attrs:
            attrs["codename"] = attrs["codename"].strip().upper()
        # Model validation handles scalar invariants; M2M values are applied
        # only after the role is saved, inside the view's transaction.
        scalars = {key: value for key, value in attrs.items() if key != "permissions"}
        super().validate(scalars)
        return attrs

    def create(self, validated_data):
        permissions = validated_data.pop("permissions", [])
        instance = UserRole(**validated_data)
        instance._history_user = self.context["request"].user
        instance.save(force_insert=True)
        instance.permissions.set(permissions)
        return instance

    def update(self, instance, validated_data):
        permissions = validated_data.pop("permissions", None)
        for field, value in validated_data.items():
            setattr(instance, field, value)
        instance._history_user = self.context["request"].user
        instance.save()
        if permissions is not None:
            instance.permissions.set(permissions)
        return instance


class PermissionCategorySerializer(serializers.ModelSerializer):
    """Permissions grouped the way a role-editing screen renders them."""

    permissions = serializers.SerializerMethodField()

    class Meta:
        model = PermissionCategory
        fields = ("id", "name", "codename", "permissions")

    def get_permissions(self, obj) -> list[dict]:
        active = [
            item
            for item in obj.permissions.all()
            if item.is_active and item.codename not in ADMIN_ONLY_PERMISSIONS
        ]
        return list(PermissionBriefSerializer(active, many=True).data)
