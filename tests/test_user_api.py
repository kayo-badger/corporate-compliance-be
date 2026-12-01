"""Auth flow and permission gating for the user module."""

import re
from datetime import timedelta
from importlib import import_module

from django.apps import apps
from django.core import mail
from django.db import connection
from django.utils import timezone
from rest_framework import status
from rest_framework_simplejwt.tokens import AccessToken, RefreshToken

from control_plane.forms import TenantUserForm
from control_plane.serializers import TenantUserCreateSerializer, TenantUserPatchSerializer
from control_plane.tenant_users import set_workspace_admin
from src.user.models import User, UserForgetPasswordRequest, UserRole
from tests.base import INTERNAL, TenantAPITestCase

BASE = f"{INTERNAL}/user-mod"


class UserAPITestCase(TenantAPITestCase):
    @staticmethod
    def get_test_schema_name():
        return "test_user_api"

    @staticmethod
    def get_test_tenant_domain():
        return "user-api.test.localhost"

    @classmethod
    def setup_tenant(cls, tenant):
        tenant.name = "User API Workspace"
        tenant.subdomain = "user-api"
        return tenant


class AuthFlowTests(UserAPITestCase):
    def test_login_returns_tokens_profile_and_permissions(self):
        user = self.make_user("teacher1", "STAFF")
        data = self.login("teacher1")

        assert set(data["tokens"]) == {"access", "refresh"}
        assert data["username"] == "teacher1"
        assert {role["codename"] for role in data["roles"]} == {
            "SYSTEM-USER",
            "STAFF",
        }
        # A staff member may record an interaction but not create catalogue services.
        assert "add_log_interaction" in data["permissions"]
        assert "add_service" not in data["permissions"]
        user.refresh_from_db()
        assert user.last_login is not None

    def test_login_by_email_also_works(self):
        self.make_user("teacher1", "STAFF")
        data = self.login("teacher1@workspace.example.com")
        assert data["username"] == "teacher1"

    def test_login_rejects_a_bad_password(self):
        self.make_user("teacher1", "STAFF")
        response = self.client.post(
            f"{BASE}/account/login",
            {"persona": "teacher1", "password": "wrong"},
            format="json",
        )
        assert response.status_code == status.HTTP_400_BAD_REQUEST

    def test_login_rejects_a_disabled_account(self):
        user = self.make_user("teacher1", "STAFF")
        user.is_active = False
        user.save(update_fields=["is_active"])

        response = self.client.post(
            f"{BASE}/account/login",
            {"persona": "teacher1", "password": self.password},
            format="json",
        )
        assert response.status_code == status.HTTP_400_BAD_REQUEST
        user.refresh_from_db()
        assert user.last_login is None

    def test_superuser_holds_every_permission(self):
        data = self.authenticate("admin", self.password)
        assert "add_service" in data["permissions"]
        assert "delete_user" in data["permissions"]

    def test_me_returns_the_same_shape_as_login(self):
        self.make_user("head1", "SUPERVISOR")
        login_data = self.authenticate("head1", self.password)

        response = self.client.get(f"{BASE}/account/me")
        assert response.status_code == status.HTTP_200_OK
        assert response.data["permissions"] == login_data["permissions"]
        assert response.data["username"] == "head1"
        assert response.json()["isActive"] is True
        for key in ("date_joined", "last_login"):
            assert response.data[key] == login_data[key]
            assert response.data[key] is not None

    def test_me_requires_authentication(self):
        assert self.client.get(f"{BASE}/account/me").status_code == status.HTTP_401_UNAUTHORIZED

    def test_profile_update_recomposes_the_full_name(self):
        self.make_user("head1", "SUPERVISOR")
        self.authenticate("head1", self.password)

        response = self.client.patch(
            f"{BASE}/account/me",
            {"firstName": "Sita", "lastName": "Sharma"},
            format="json",
        )
        assert response.status_code == status.HTTP_200_OK
        assert User.objects.get(username="head1").full_name == "Sita Sharma"

    def test_change_password_then_sign_in_with_it(self):
        self.make_user("head1", "SUPERVISOR")
        self.authenticate("head1", self.password)

        response = self.client.patch(f"{BASE}/account/me", {}, format="json")
        assert response.status_code == status.HTTP_200_OK

        response = self.client.post(
            f"{BASE}/account/change-password",
            {"currentPassword": self.password, "newPassword": "BrandNew!2345"},
            format="json",
        )
        assert response.status_code == status.HTTP_200_OK

        self.client.credentials()
        self.login("head1", "BrandNew!2345")

    def test_change_password_rejects_a_wrong_current_password(self):
        self.make_user("head1", "SUPERVISOR")
        self.authenticate("head1", self.password)

        response = self.client.post(
            f"{BASE}/account/change-password",
            {"currentPassword": "nope", "newPassword": "BrandNew!2345"},
            format="json",
        )
        assert response.status_code == status.HTTP_400_BAD_REQUEST

    def test_logout_blacklists_the_refresh_token(self):
        self.make_user("head1", "SUPERVISOR")
        data = self.authenticate("head1", self.password)

        response = self.client.post(
            f"{BASE}/account/logout", {"refresh": data["tokens"]["refresh"]}, format="json"
        )
        assert response.status_code == status.HTTP_200_OK

        response = self.client.post(
            f"{BASE}/account/token/refresh",
            {"refresh": data["tokens"]["refresh"]},
            format="json",
        )
        assert response.status_code == status.HTTP_401_UNAUTHORIZED

    def test_tokens_are_bound_to_the_current_tenant_schema(self):
        self.make_user("teacher1", "STAFF")
        data = self.login("teacher1")

        valid_refresh = self.client.post(
            f"{BASE}/account/token/refresh",
            {"refresh": data["tokens"]["refresh"]},
            format="json",
        )
        assert valid_refresh.status_code == status.HTTP_200_OK
        assert AccessToken(valid_refresh.data["access"])["tenant_schema"] == self.tenant.schema_name

        access = AccessToken(data["tokens"]["access"])
        access["tenant_schema"] = "another_workspace"
        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {access}")
        assert self.client.get(f"{BASE}/account/me").status_code == status.HTTP_401_UNAUTHORIZED

        refresh = RefreshToken(data["tokens"]["refresh"])
        refresh["tenant_schema"] = "another_workspace"
        self.client.credentials()
        response = self.client.post(
            f"{BASE}/account/token/refresh", {"refresh": str(refresh)}, format="json"
        )
        assert response.status_code == status.HTTP_401_UNAUTHORIZED


class PasswordRecoveryTests(UserAPITestCase):
    def setUp(self):
        super().setUp()
        self.enterContext(
            self.settings(EMAIL_BACKEND="django.core.mail.backends.locmem.EmailBackend")
        )
        self.user = self.make_user("recovery-user")
        self.user.must_change_password = True
        self.user.save(update_fields=["must_change_password"])

    def post_recovery(self, step, **payload):
        return self.client.post(f"{BASE}/account/password-reset/{step}", payload, format="json")

    def request_code(self):
        assert self.post_recovery("request", persona=self.user.email).status_code == 200
        assert mail.outbox[-1].to == [self.user.email]
        return re.search(r"reset code is: (\d{6})", mail.outbox[-1].body).group(1)

    def test_expired_code_and_verified_session_require_a_new_code(self):
        code = self.request_code()
        verification = self.post_recovery("verify", persona=self.user.username, code=code)
        assert verification.status_code == 200
        UserForgetPasswordRequest.objects.filter(user=self.user).update(
            expires_at=timezone.now() - timedelta(seconds=1)
        )
        assert self.post_recovery("verify", persona=self.user.email, code=code).status_code == 400
        confirmation = self.post_recovery(
            "confirm", resetToken=verification.data["reset_token"], newPassword="Replacement!421"
        )
        assert confirmation.status_code == 400
        self.user.refresh_from_db()
        assert self.user.must_change_password and self.user.check_password(self.password)

    def test_first_login_recovery_requires_new_password_and_consumes_token(self):
        code = self.request_code()
        verification = self.post_recovery("verify", persona=self.user.email, code=code)
        token = verification.data["reset_token"]
        assert (
            self.post_recovery("confirm", resetToken=token, newPassword=self.password).status_code
            == 400
        )
        new_password = "  Replacement!421  "
        assert (
            self.post_recovery("confirm", resetToken=token, newPassword=new_password).status_code
            == 200
        )
        assert (
            self.post_recovery("confirm", resetToken=token, newPassword="NextOne!421").status_code
            == 400
        )
        assert not self.login(self.user.username, new_password)["must_change_password"]

    def test_setup_migration_only_marks_unused_accounts_without_completed_recovery(self):
        unused = self.make_user("unused")
        signed_in = self.make_user("signed-in")
        self.login(signed_in.username)
        code = self.request_code()
        verified = self.post_recovery("verify", persona=self.user.email, code=code)
        assert (
            self.post_recovery(
                "confirm", resetToken=verified.data["reset_token"], newPassword="Recovered!4231"
            ).status_code
            == 200
        )
        migration = import_module("src.user.migrations.0004_require_setup_for_unused_accounts")
        with connection.schema_editor(atomic=False) as editor:
            migration.require_setup_for_unused_accounts(apps, editor)
        for account, expected in ((unused, True), (signed_in, False), (self.user, False)):
            account.refresh_from_db()
            assert account.must_change_password is expected


class TemporaryPasswordTests(UserAPITestCase):
    def test_platform_created_and_replaced_passwords_require_setup(self):
        for suffix, factory in (("form", TenantUserForm), ("api", TenantUserCreateSerializer)):
            username = f"panel-{suffix}"
            with self.subTest(source=suffix):
                data = {
                    "username": username,
                    "email": f"{username}@example.test",
                    "password": "  TemporaryStaff!1234  ",
                    "is_staff": True,
                    "is_active": True,
                }
                entry = factory(data=data)
                assert entry.is_valid(), entry.errors
                user = entry.save()
                assert self.login(username, data["password"])["must_change_password"]
                user.must_change_password = False
                user.save(update_fields=["must_change_password"])
                edit = TenantUserPatchSerializer(user, data={"first_name": "Edited"}, partial=True)
                assert edit.is_valid(), edit.errors
                assert not edit.save().must_change_password
                replacement = TenantUserPatchSerializer(
                    user, data={"password": "OtherStaff!234"}, partial=True
                )
                assert replacement.is_valid(), replacement.errors
                assert replacement.save().must_change_password

    def create_staff(self, username="new-teacher", role="STAFF"):
        self.authenticate_as_admin()
        response = self.client.post(
            f"{BASE}/users",
            {
                "username": username,
                "email": f"{username}@workspace.example.com",
                "password": self.password,
                "roles": [UserRole.objects.get(codename=role).pk],
            },
            format="json",
        )
        assert response.status_code == status.HTTP_201_CREATED, response.data
        return User.objects.get(pk=response.data["id"])

    def test_new_staff_logins_and_profile_require_password_replacement(self):
        for role in ("STAFF", "SUPERVISOR", "MANAGER"):
            with self.subTest(role=role):
                user = self.create_staff(username=role.lower(), role=role)
                assert user.must_change_password is True
                assert user.created_by_id == self.admin.pk
                assert user.history.first().must_change_password is True
                assert user.history.first().history_user_id == self.admin.pk
                self.client.credentials()
                login = self.authenticate(user.username)
                assert login["must_change_password"] is True
                response = self.client.get(f"{BASE}/account/me")
                assert response.status_code == status.HTTP_200_OK
                assert response.json()["mustChangePassword"] is True

    def test_temporary_password_blocks_staff_features_until_replaced(self):
        user = self.create_staff()
        self.authenticate(user.username)
        clients_url = f"{INTERNAL}/crm/clients"
        assert self.client.get(clients_url).status_code == status.HTTP_403_FORBIDDEN

        response = self.client.post(
            f"{BASE}/account/change-password",
            {"currentPassword": self.password, "newPassword": "PrivateTeacher!2345"},
            format="json",
        )
        assert response.status_code == status.HTTP_200_OK, response.data
        user.refresh_from_db()
        assert user.must_change_password is False
        assert user.check_password("PrivateTeacher!2345")
        assert user.created_by_id == self.admin.pk
        assert user.history.first().must_change_password is False
        assert user.history.first().history_user_id == user.pk
        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {response.data['tokens']['access']}")
        assert self.client.get(clients_url).status_code == status.HTTP_200_OK
        # Password replacement unlocks permitted corporate features.
        assert self.client.get(f"{BASE}/users").status_code == status.HTTP_403_FORBIDDEN
        assert self.client.get(f"{BASE}/account/me").json()["mustChangePassword"] is False
        self.client.credentials()
        login = self.login(user.username, "PrivateTeacher!2345")
        assert login["must_change_password"] is False
        assert "add_log_interaction" in login["permissions"]

    def test_rejected_password_changes_keep_the_first_login_requirement(self):
        user = self.create_staff()
        self.authenticate(user.username)
        history_count = user.history.count()
        for current, new, field in (
            ("wrong-password", "PrivateTeacher!2345", "currentPassword"),
            (self.password, self.password, "newPassword"),
            (self.password, "123", "newPassword"),
        ):
            response = self.client.post(
                f"{BASE}/account/change-password",
                {"currentPassword": current, "newPassword": new},
                format="json",
            )
            assert response.status_code == status.HTTP_400_BAD_REQUEST
            assert field in response.json()
            user.refresh_from_db()
            assert user.must_change_password is True
            assert user.check_password(self.password)
            assert user.history.count() == history_count

    def test_replacing_a_draft_password_sets_the_first_login_requirement(self):
        self.authenticate_as_admin()
        user = self.make_user("draft-teacher", "STAFF")
        assert user.must_change_password is False
        response = self.client.patch(
            f"{BASE}/users/{user.pk}", {"password": "ReplacedTemporary!2345"}, format="json"
        )
        assert response.status_code == status.HTTP_200_OK, response.data
        user.refresh_from_db()
        assert user.must_change_password is True
        assert user.created_by_id is None
        self.client.credentials()
        assert self.login(user.username, "ReplacedTemporary!2345")["must_change_password"] is True

    def test_role_edits_do_not_force_another_password_change(self):
        user = self.make_user("existing-teacher", "STAFF")
        self.login(user.username)
        self.authenticate_as_admin()
        response = self.client.patch(f"{BASE}/users/{user.pk}", {"roles": []}, format="json")
        assert response.status_code == status.HTTP_200_OK, response.data
        user.refresh_from_db()
        assert user.must_change_password is False

    def test_superuser_cannot_bypass_a_pending_password_change(self):
        self.admin.must_change_password = True
        self.admin.save(update_fields=["must_change_password"])
        login = self.authenticate_as_admin()
        assert login["must_change_password"] is True
        assert self.client.get(f"{BASE}/users").status_code == status.HTTP_403_FORBIDDEN
        assert self.client.get(f"{BASE}/account/me").status_code == status.HTTP_200_OK
        response = self.client.post(
            f"{BASE}/account/change-password",
            {"currentPassword": self.password, "newPassword": "PrivateAdmin!2345"},
            format="json",
        )
        assert response.status_code == status.HTTP_200_OK, response.data
        assert self.client.get(f"{BASE}/users").status_code == status.HTTP_401_UNAUTHORIZED
        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {response.data['tokens']['access']}")
        assert self.client.get(f"{BASE}/users").status_code == status.HTTP_200_OK


class PermissionGatingTests(UserAPITestCase):
    def test_a_teacher_cannot_list_users(self):
        self.make_user("teacher1", "STAFF")
        self.authenticate("teacher1", self.password)

        assert self.client.get(f"{BASE}/users").status_code == status.HTTP_403_FORBIDDEN

    def test_a_department_head_has_no_account_access(self):
        """
        Accounts and roles stay with the principal.

        A head adds teachers through the teacher endpoint, which creates the
        sign-in for them, so they never need rights that would expose every
        account in the workspace.
        """
        self.make_user("head1", "SUPERVISOR")
        self.authenticate("head1")

        assert self.client.get(f"{BASE}/users").status_code == status.HTTP_403_FORBIDDEN
        assert self.client.get(f"{BASE}/roles").status_code == status.HTTP_403_FORBIDDEN

        response = self.client.post(
            f"{BASE}/users",
            {"username": "new1", "email": "new1@workspace.example.com", "password": "NewPass!2345"},
            format="json",
        )
        assert response.status_code == status.HTTP_403_FORBIDDEN

    def test_a_superuser_can_create_a_user_with_roles(self):
        self.authenticate("admin", self.password)
        teacher_role = UserRole.objects.get(codename="STAFF")

        response = self.client.post(
            f"{BASE}/users",
            {
                "username": "new1",
                "email": "new1@workspace.example.com",
                "password": "NewPass!2345",
                "firstName": "Hari",
                "lastName": "Bhatta",
                "roles": [teacher_role.pk],
            },
            format="json",
        )
        assert response.status_code == status.HTTP_201_CREATED, response.data
        assert response.data["message"] == "User created successfully."

        created = User.objects.get(username="new1")
        assert created.full_name == "Hari Bhatta"

        # SYSTEM-USER is attached to every internal account, not chosen.
        assert set(created.roles.values_list("codename", flat=True)) == {
            "STAFF",
            "SYSTEM-USER",
        }

    def test_creating_a_user_rejects_a_weak_password(self):
        self.authenticate("admin", self.password)
        response = self.client.post(
            f"{BASE}/users",
            {"username": "new1", "email": "new1@workspace.example.com", "password": "123"},
            format="json",
        )
        assert response.status_code == status.HTTP_400_BAD_REQUEST
        assert "password" in response.data

    def test_creating_a_user_rejects_a_duplicate_email(self):
        self.authenticate("admin", self.password)
        self.make_user("taken")

        response = self.client.post(
            f"{BASE}/users",
            {
                "username": "other",
                "email": "taken@workspace.example.com",
                "password": "NewPass!2345",
            },
            format="json",
        )
        assert response.status_code == status.HTTP_400_BAD_REQUEST
        assert "email" in response.data

    def test_account_list_exposes_never_and_completed_sign_in_states(self):
        never_signed_in = self.make_user("newstaff")
        signed_in = self.make_user("existingstaff")
        self.login(signed_in.username)
        self.authenticate_as_admin()

        response = self.client.get(f"{BASE}/users?limit=0")

        assert response.status_code == status.HTTP_200_OK
        rows = {row["username"]: row for row in response.data["results"]}
        assert rows[never_signed_in.username]["last_login"] is None
        assert rows[signed_in.username]["last_login"] is not None

    def test_account_details_and_password_can_be_corrected_before_first_sign_in(self):
        self.authenticate_as_admin()
        user = self.make_user("draftstaff")
        teacher = UserRole.objects.get(codename="STAFF")

        response = self.client.patch(
            f"{BASE}/users/{user.pk}",
            {
                "username": "correctedstaff",
                "firstName": "Corrected",
                "lastName": "Name",
                "email": "corrected@workspace.example.com",
                "password": "CorrectedPass!234",
                "roles": [teacher.pk],
            },
            format="json",
        )

        assert response.status_code == status.HTTP_200_OK, response.data
        user.refresh_from_db()
        assert user.username == "correctedstaff"
        assert user.full_name == "Corrected Name"
        assert user.check_password("CorrectedPass!234")
        assert set(user.roles.values_list("codename", flat=True)) == {
            "SYSTEM-USER",
            "STAFF",
        }

    def test_workspace_admin_can_edit_identity_and_roles_after_first_sign_in(self):
        user = self.make_user("existingstaff", "STAFF")
        self.login(user.username)
        manager = self.make_user("workspace-manager")
        set_workspace_admin(manager, True, None)
        self.authenticate(manager.username)
        head = UserRole.objects.get(codename="SUPERVISOR")

        identity_response = self.client.patch(
            f"{BASE}/users/{user.pk}",
            {"firstName": "Changed"},
            format="json",
        )
        role_response = self.client.patch(
            f"{BASE}/users/{user.pk}",
            {"roles": [head.pk]},
            format="json",
        )

        assert identity_response.status_code == status.HTTP_200_OK, identity_response.data
        assert role_response.status_code == status.HTTP_200_OK, role_response.data
        user.refresh_from_db()
        assert user.first_name == "Changed"
        assert set(user.roles.values_list("codename", flat=True)) == {
            "SYSTEM-USER",
            "SUPERVISOR",
        }

    def test_admin_can_deactivate_and_reactivate_a_signed_in_account(self):
        user = self.make_user("existingstaff", "STAFF")
        session = self.login(user.username)
        self.authenticate_as_admin()

        disabled = self.client.patch(f"{BASE}/users/{user.pk}", {"isActive": False}, format="json")
        assert disabled.status_code == status.HTTP_200_OK, disabled.data

        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {session['tokens']['access']}")
        assert self.client.get(f"{BASE}/account/me").status_code == status.HTTP_401_UNAUTHORIZED

        self.client.credentials()
        rejected = self.client.post(
            f"{BASE}/account/login",
            {"persona": user.username, "password": self.password},
            format="json",
        )
        assert rejected.status_code == status.HTTP_400_BAD_REQUEST

        self.authenticate_as_admin()
        enabled = self.client.patch(f"{BASE}/users/{user.pk}", {"isActive": True}, format="json")
        assert enabled.status_code == status.HTTP_200_OK, enabled.data

        self.client.credentials()
        assert self.login(user.username)["username"] == user.username

    def test_admin_cannot_deactivate_its_own_superuser_account(self):
        self.authenticate_as_admin()

        response = self.client.patch(
            f"{BASE}/users/{self.admin.pk}", {"isActive": False}, format="json"
        )

        assert response.status_code == status.HTTP_400_BAD_REQUEST
        assert "is_active" in response.data

    def test_system_managed_roles_cannot_be_assigned_by_id(self):
        self.authenticate_as_admin()
        student_role = UserRole.objects.get(codename="SYSTEM-USER")

        response = self.client.post(
            f"{BASE}/users",
            {
                "username": "staff",
                "email": "staff@workspace.example.com",
                "password": "StaffPass!234",
                "roles": [student_role.pk],
            },
            format="json",
        )

        assert response.status_code == status.HTTP_400_BAD_REQUEST
        assert "roles" in response.data

    def test_delete_archives_rather_than_removes(self):
        self.authenticate("admin", self.password)
        victim = self.make_user("leaver")

        response = self.client.delete(f"{BASE}/users/{victim.pk}")
        assert response.status_code == status.HTTP_200_OK

        victim.refresh_from_db()
        assert victim.is_archived is True
        assert victim.is_active is False
        assert victim.archived_at is not None
        assert victim.history.first().history_user_id == self.admin.pk
        assert self.client.get(f"{BASE}/users/{victim.pk}").status_code == status.HTTP_404_NOT_FOUND

    def test_a_user_cannot_archive_themselves(self):
        self.authenticate("admin", self.password)
        response = self.client.delete(f"{BASE}/users/{self.admin.pk}")
        assert response.status_code == status.HTTP_400_BAD_REQUEST

    def test_superuser_roles_cannot_be_changed(self):
        self.authenticate_as_admin()
        teacher_role = UserRole.objects.get(codename="STAFF")

        response = self.client.patch(
            f"{BASE}/users/{self.admin.pk}",
            {"roles": [teacher_role.pk]},
            format="json",
        )

        assert response.status_code == status.HTTP_400_BAD_REQUEST
        assert "roles" in response.data

    def test_put_is_not_offered(self):
        self.authenticate("admin", self.password)
        response = self.client.put(f"{BASE}/users/{self.admin.pk}", {}, format="json")
        assert response.status_code == status.HTTP_405_METHOD_NOT_ALLOWED

    def test_roles_and_permissions_are_readable_for_a_role_screen(self):
        self.authenticate("admin", self.password)

        roles = self.client.get(f"{BASE}/roles")
        assert roles.status_code == status.HTTP_200_OK
        codenames = {row["codename"] for row in roles.data["results"]}
        assert {"STAFF", "SUPERVISOR", "MANAGER"} <= codenames

        catalogue = self.client.get(f"{BASE}/permissions")
        assert catalogue.status_code == status.HTTP_200_OK
        categories = {row["codename"] for row in catalogue.data}
        assert {"CLIENT", "COMPANY", "SERVICE", "ENQUIRY_LOG"} <= categories

    def test_internal_roles_survive_an_edit_that_omits_them(self):
        """The picker never offers them, so a save must not strip them."""
        self.authenticate_as_admin()
        teacher_role = UserRole.objects.get(codename="STAFF")
        head_role = UserRole.objects.get(codename="SUPERVISOR")

        response = self.client.post(
            f"{BASE}/users",
            {
                "username": "new1",
                "email": "new1@workspace.example.com",
                "password": "NewPass!2345",
                "roles": [teacher_role.pk],
            },
            format="json",
        )
        created = User.objects.get(pk=response.data["id"])

        self.client.patch(f"{BASE}/users/{created.pk}", {"roles": [head_role.pk]}, format="json")

        assert set(created.roles.values_list("codename", flat=True)) == {
            "SUPERVISOR",
            "SYSTEM-USER",
        }

    def test_the_role_picker_can_ask_for_assignable_roles_only(self):
        self.authenticate_as_admin()

        response = self.client.get(f"{BASE}/roles?assignable=true&limit=0")
        codenames = {row["codename"] for row in response.data["results"]}

        assert codenames == {
            "STAFF",
            "MANAGER",
            "SUPERVISOR",
            "CLIENT-COORDINATOR",
            "COMPLIANCE-OFFICER",
            "BILLING-CLERK",
        }
        assert "SYSTEM-USER" not in codenames
        assert "STUDENT" not in codenames

    def test_public_user_role_is_gone(self):
        assert not UserRole.objects.filter(codename="PUBLIC-USER").exists()
