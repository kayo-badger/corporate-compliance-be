from django.core.management import call_command
from django.db import connection
from django_tenants.test.cases import TenantTestCase
from django_tenants.utils import schema_context
from rest_framework.test import APIClient

from control_plane.auth import PLATFORM_JWT_COOKIE, generate_token
from control_plane.models import PlatformUser
from src.catalog.models import Service
from src.libs.permissions import get_permissions_for_user
from src.user.constants import WORKSPACE_ADMIN_ROLE
from src.user.models import Permission, User, UserRole
from src.user.workspace_admin import refresh_admin_permissions


class PlatformUserProvisioningTests(TenantTestCase):
    def test_platform_cookie_provisions_and_updates_first_tenant_user(self):
        connection.set_schema_to_public()
        self.addCleanup(connection.set_tenant, self.tenant)
        call_command("bootstrap_platform", domain="localhost", verbosity=0)
        admin = PlatformUser.objects.create(username="qa-platform", is_platform_admin=True)
        client = APIClient(HTTP_HOST="localhost")
        url = f"/api/control-plane-mod/clients/{self.tenant.pk}/users"
        payload = {
            "username": "qauser",
            "email": "qa@example.test",
            "password": "PanelTest!123",
            "is_staff": True,
        }
        self.assertIn(client.post(url, payload, format="json").status_code, (401, 403))
        client.cookies[PLATFORM_JWT_COOKIE] = generate_token(admin.pk)
        created = client.post(url, payload, format="json")
        self.assertEqual(created.status_code, 201, created.data)
        user_id = created.data["id"]
        with schema_context(self.tenant.schema_name):
            user = User.objects.get(pk=user_id)
            self.assertTrue(user.check_password(payload["password"]))
            role = user.roles.get(codename=WORKSPACE_ADMIN_ROLE, is_system_managed=True)
            self.assertFalse(user.is_superuser)
            permissions = set(
                Permission.objects.filter(is_active=True).values_list("codename", flat=True)
            )
            self.assertIn("view_company_bill", permissions)
            self.assertTrue(user.must_change_password)
            self.assertEqual(get_permissions_for_user(user), [])
            self.assertSetEqual(
                set(role.permissions.values_list("codename", flat=True)), permissions
            )
            self.assertEqual(list(user.history.values_list("history_type", flat=True)), ["~", "+"])
            self.assertEqual(Service.objects.filter(created_by=user).count(), 44)

        updated = client.patch(f"{url}/{user_id}", {"is_active": False}, format="json")
        self.assertEqual(updated.status_code, 200, updated.data)
        with schema_context(self.tenant.schema_name):
            user.refresh_from_db()
            self.assertFalse(user.is_active)
            self.assertEqual(
                list(user.history.values_list("history_user_id", "history_change_reason")),
                [(None, f"Platform administrator #{admin.pk}")] * 3,
            )

        restricted = client.post(
            url,
            {
                **payload,
                "username": "restricted",
                "email": "restricted@example.test",
                "workspace_admin": False,
            },
            format="json",
        )
        self.assertEqual(restricted.status_code, 201, restricted.data)
        with schema_context(self.tenant.schema_name):
            self.assertFalse(User.objects.get(pk=restricted.data["id"]).roles.exists())
        changed = client.patch(
            f"{url}/{user_id}", {"is_active": True, "workspace_admin": False}, format="json"
        )
        self.assertEqual(changed.status_code, 200, changed.data)
        with schema_context(self.tenant.schema_name):
            self.assertEqual(get_permissions_for_user(User.objects.get(pk=user_id)), [])
        restored = client.patch(f"{url}/{user_id}", {"workspace_admin": True}, format="json")
        self.assertEqual(restored.status_code, 200, restored.data)
        self.assertTrue(client.get(f"{url}/{user_id}").data["workspace_admin"])

        tenant_client = APIClient(HTTP_HOST=self.tenant.get_primary_domain().domain)
        login = tenant_client.post(
            "/api/v1/internal/user-mod/account/login",
            {"persona": payload["username"], "password": payload["password"]},
            format="json",
        )
        self.assertEqual(login.status_code, 200, login.data)
        self.assertTrue(login.data["must_change_password"])
        tenant_client.credentials(HTTP_AUTHORIZATION=f"Bearer {login.data['tokens']['access']}")
        self.assertEqual(
            tenant_client.get("/api/v1/internal/core/dashboard-summary").status_code, 403
        )
        changed_password = tenant_client.post(
            "/api/v1/internal/user-mod/account/change-password",
            {"currentPassword": payload["password"], "newPassword": "PrivateWorkspace!567"},
            format="json",
        )
        self.assertEqual(changed_password.status_code, 200, changed_password.data)
        tenant_client.credentials(
            HTTP_AUTHORIZATION=f"Bearer {changed_password.data['tokens']['access']}"
        )
        me = tenant_client.get("/api/v1/internal/user-mod/account/me").json()
        self.assertFalse(me["mustChangePassword"])
        self.assertEqual(set(me["permissions"]), permissions)
        self.assertIn(WORKSPACE_ADMIN_ROLE, [role["codename"] for role in me["roles"]])
        self.assertEqual(
            tenant_client.get("/api/v1/internal/core/dashboard-summary").status_code, 200
        )

        with schema_context(self.tenant.schema_name):
            restricted_user = User.objects.get(pk=restricted.data["id"])
            restricted_user.set_password("PrivateEditor!567")
            restricted_user.must_change_password = False
            restricted_user.save(update_fields=["password", "must_change_password"])
            editor = UserRole.objects.create(
                name="Account editor", codename="ACCOUNT-EDITOR", created_by=user
            )
            editor.permissions.set(
                Permission.objects.filter(codename__in=["edit_user", "delete_user"])
            )
            restricted_user.roles.add(editor)
            new_permission = Permission.objects.create(
                name="Future feature",
                codename="view_future_feature",
                permission_category=Permission.objects.first().permission_category,
            )
            refresh_admin_permissions(sender=None, using=connection.alias)
            self.assertTrue(role.permissions.filter(pk=new_permission.pk).exists())
            self.assertNotIn(new_permission.codename, get_permissions_for_user(restricted_user))
        tenant_client.force_authenticate(restricted_user)
        target = f"/api/v1/internal/user-mod/users/{user_id}"
        self.assertEqual(
            tenant_client.patch(target, {"isActive": False}, format="json").status_code, 403
        )
        self.assertEqual(tenant_client.delete(target).status_code, 403)
