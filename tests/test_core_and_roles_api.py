"""Organization singleton and dynamic-role contracts in real tenant schemas."""

from django.core.exceptions import ValidationError
from django.core.management import call_command
from django.db import IntegrityError, connection, transaction
from django_tenants.utils import schema_context

from src.core.models import OrganizationDetails
from src.user.models import Permission, PermissionCategory, User, UserRole
from tenants.models import Domain, Tenant
from tests.base import INTERNAL, TenantAPITestCase

ORG = f"{INTERNAL}/core/organization-details"
ROLES = f"{INTERNAL}/user-mod/roles"
PERMISSIONS = f"{INTERNAL}/user-mod/permissions"


class CoreAndRoleAPITests(TenantAPITestCase):
    @staticmethod
    def get_test_schema_name():
        return "test_core_roles"

    @staticmethod
    def get_test_tenant_domain():
        return "core-roles.test.localhost"

    @classmethod
    def setup_tenant(cls, tenant):
        tenant.name = "Core and Roles QA"
        tenant.subdomain = "core-roles-qa"
        return tenant

    def setUp(self):
        super().setUp()
        self.authenticate_as_admin()

    def create_organization(self, **fields):
        response = self.client.post(ORG, {"name": "Our Organization", **fields}, format="json")
        assert response.status_code == 201, response.data
        return response

    def create_role(self, **fields):
        response = self.client.post(ROLES, {"name": "Custom Staff", **fields}, format="json")
        assert response.status_code == 201, response.data
        return response

    def grant(self, user, *codes):
        role = UserRole.objects.create(
            name=f"Permissions for {user.username}",
            codename=f"GRANT_{user.pk}",
            created_by=self.admin,
        )
        role.permissions.set(Permission.objects.filter(codename__in=codes))
        user.roles.add(role)
        return role

    def test_organization_is_explicitly_initialized_and_read_has_no_side_effect(self):
        assert self.client.get(ORG).status_code == 404
        assert not OrganizationDetails.objects.exists()
        assert self.client.patch(ORG, {"name": "Missing"}, format="json").status_code == 404
        response = self.create_organization(
            legalName="Legal Name",
            registrationNumber="REG-001",
            pan="123456789",
            email="office@example.com",
            phone="+977 9800000000",
            address="Kathmandu",
            websiteUrl="https://example.com",
            logoUrl="https://example.com/logo.png",
        )
        assert response.json()["legalName"] == "Legal Name"
        assert self.client.get(ORG).json()["registrationNumber"] == "REG-001"
        duplicate = self.client.post(ORG, {"name": "Another"}, format="json")
        assert duplicate.status_code == 409
        assert OrganizationDetails.objects.count() == 1

    def test_organization_partial_edit_clears_optional_text_and_stamps_history(self):
        self.create_organization(email="office@example.com", tagline="Old tagline")
        response = self.client.patch(ORG, {"tagline": "New tagline", "email": ""}, format="json")
        assert response.status_code == 200, response.data
        saved = OrganizationDetails.objects.get()
        assert saved.name == "Our Organization"
        assert saved.tagline == "New tagline"
        assert saved.email == ""
        assert saved.created_by_id == self.admin.pk == saved.updated_by_id
        assert saved.history.count() == 2
        assert saved.history.first().history_user_id == self.admin.pk
        audit = self.client.get(f"{INTERNAL}/audit-mod/trail", {"resource": "organization-details"})
        assert audit.status_code == 200
        assert audit.data["count"] == 2

    def test_organization_validates_fields_and_rejects_server_owned_input(self):
        for body in (
            {},
            {"name": " "},
            {"name": "Bad", "email": "invalid"},
            {"name": "Bad", "websiteUrl": "ftp://example.com"},
            {"name": "Bad", "logoUrl": "javascript:alert(1)"},
            {"name": "Bad", "createdBy": self.admin.pk},
            {"name": "Bad", "tenantId": 1},
            {"name": "Bad", "id": 2},
            {"name": "Bad", "isArchived": True},
            {"name": "Bad", "typo": True},
        ):
            response = self.client.post(ORG, body, format="json")
            assert response.status_code == 400, response.data
        assert not OrganizationDetails.objects.exists()

    def test_organization_permissions_and_unsupported_methods(self):
        self.create_organization()
        user = self.make_user("organization-reader")
        role = self.grant(user, "view_organization_details")
        self.authenticate(user.username)
        assert self.client.get(ORG).status_code == 200
        assert self.client.post(ORG, {"name": "Denied"}, format="json").status_code == 403
        assert self.client.patch(ORG, {"name": "Denied"}, format="json").status_code == 403
        edit = Permission.objects.get(codename="update_organization_details")
        UserRole.objects.get(codename="SYSTEM-USER").permissions.add(edit)
        assert self.client.patch(ORG, {"name": "Denied"}, format="json").status_code == 403
        role.permissions.add(edit)
        assert self.client.patch(ORG, {"name": "Updated"}, format="json").status_code == 200
        role.permissions.remove(edit)
        assert self.client.patch(ORG, {"name": "Denied"}, format="json").status_code == 403
        self.authenticate_as_admin()
        assert self.client.delete(ORG).status_code == 405
        assert self.client.put(ORG, {"name": "Denied"}, format="json").status_code == 405

    def test_singleton_and_live_state_are_enforced_in_models_and_database(self):
        self.create_organization()
        for record in (
            OrganizationDetails(id=2, name="Extra", created_by=self.admin),
            OrganizationDetails(id=1, name="Disabled", is_active=False, created_by=self.admin),
        ):
            with self.assertRaises(ValidationError):
                record.save()
        with self.assertRaises(IntegrityError), transaction.atomic():
            OrganizationDetails.objects.bulk_create(
                [OrganizationDetails(id=2, name="Bypass", created_by=self.admin)]
            )

    def test_starter_roles_are_assignable_and_limit_real_api_access(self):
        picked = self.client.get(ROLES, {"assignable": "true", "limit": 0}).json()["results"]
        by_code = {row["codename"]: row["id"] for row in picked}
        paths = ["crm/clients", "crm/companies", "engagements/", "billing/bills", "user-mod/roles"]
        for code, expected in (
            ("CLIENT-COORDINATOR", [200, 200, 403, 403, 403]),
            ("COMPLIANCE-OFFICER", [200, 200, 200, 403, 403]),
            ("BILLING-CLERK", [403, 403, 403, 200, 403]),
        ):
            with self.subTest(code=code):
                self.authenticate_as_admin()
                account = self.make_user(code.lower())
                role = UserRole.objects.get(pk=by_code[code])
                assert role.created_by == self.admin
                assert not account.roles.filter(pk=role.pk).exists()
                assigned = self.client.patch(
                    f"{INTERNAL}/user-mod/users/{account.pk}", {"roles": [role.pk]}, format="json"
                )
                assert assigned.status_code == 200, assigned.data
                login = self.authenticate(account.username, self.password)
                write_capabilities = {
                    "CLIENT-COORDINATOR": {
                        "add_client",
                        "update_enquiry_log",
                        "add_log_interaction",
                    },
                    "COMPLIANCE-OFFICER": {
                        "add_company",
                        "update_company_licence",
                        "add_company_service",
                    },
                    "BILLING-CLERK": {"add_company_bill", "update_company_bill"},
                }
                effective = set(login["permissions"])
                assert write_capabilities[code] <= effective
                assert all(
                    not effective.intersection(caps)
                    for other, caps in write_capabilities.items()
                    if other != code
                )
                assert "edit_user" not in login["permissions"]
                assert "manage_company_discount" not in login["permissions"]
                assert not any(p.startswith("delete_") for p in login["permissions"])
                assert [
                    self.client.get(f"{INTERNAL}/{path}").status_code for path in paths
                ] == expected
                assert (
                    self.client.post(f"{INTERNAL}/catalog/services", {}, format="json").status_code
                    == 403
                )

    def test_role_seed_preserves_customized_archived_and_colliding_roles(self):
        role = UserRole.objects.get(codename="CLIENT-COORDINATOR")
        role.permissions.clear()
        role.name = "Front Desk"
        role.save()
        archived = UserRole.objects.get(codename="COMPLIANCE-OFFICER")
        archived.is_archived = True
        archived.save()
        UserRole.objects.get(codename="BILLING-CLERK").delete()
        custom = UserRole.objects.create(
            name="billing clerk", codename="LOCAL-BILLING", created_by=self.admin
        )
        call_command("seed_roles", self.tenant.schema_name)
        assert not role.permissions.exists()
        archived.refresh_from_db()
        assert archived.is_archived
        assert not UserRole.objects.filter(codename="BILLING-CLERK").exists()
        assert not custom.permissions.exists()
        custom.name = "Local billing desk"
        custom.save()
        call_command("seed_roles", self.tenant.schema_name)
        created = UserRole.objects.get(codename="BILLING-CLERK")
        assert set(created.permissions.values_list("codename", flat=True)) == {
            "view_company_bill",
            "add_company_bill",
            "update_company_bill",
        }
        assert created.history.first().history_user_id == self.admin.pk

    def test_create_and_update_dynamic_role_with_permission_ids(self):
        permission = Permission.objects.get(codename="view_client")
        created = self.create_role(permissionIds=[permission.pk])
        role = UserRole.objects.get(pk=created.data["id"])
        assert role.codename == "CUSTOM_STAFF"
        assert created.json()["permissions"][0]["codename"] == "view_client"
        assert "permissionIds" not in created.json()
        response = self.client.patch(f"{ROLES}/{role.pk}", {"name": "Client Reader"}, format="json")
        assert response.status_code == 200, response.data
        role.refresh_from_db()
        assert role.name == "Client Reader"
        assert role.permissions.get() == permission
        assert role.updated_by_id == self.admin.pk
        assert role.history.first().history_user_id == self.admin.pk
        assert role.history.first().permissions.get().permission_id == permission.pk
        assert self.client.get(f"{ROLES}?search=Reader&limit=0").data["count"] == 1

    def test_role_permission_edits_and_deactivation_apply_to_existing_session(self):
        permission = Permission.objects.get(codename="view_client")
        role_id = self.create_role(permissionIds=[permission.pk]).data["id"]
        user = self.make_user("dynamic-reader")
        user.roles.add(UserRole.objects.get(pk=role_id))
        token = self.login(user.username)["tokens"]["access"]
        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {token}")
        assert self.client.get(f"{INTERNAL}/crm/clients").status_code == 200
        self.authenticate_as_admin()
        assert (
            self.client.patch(
                f"{ROLES}/{role_id}", {"permissionIds": []}, format="json"
            ).status_code
            == 200
        )
        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {token}")
        assert self.client.get(f"{INTERNAL}/crm/clients").status_code == 403
        self.authenticate_as_admin()
        self.client.patch(
            f"{ROLES}/{role_id}",
            {"permissionIds": [permission.pk], "isActive": False},
            format="json",
        )
        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {token}")
        assert self.client.get(f"{INTERNAL}/crm/clients").status_code == 403
        self.authenticate_as_admin()
        self.client.patch(f"{ROLES}/{role_id}", {"isActive": True}, format="json")
        self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {token}")
        assert self.client.get(f"{INTERNAL}/crm/clients").status_code == 200

    def test_role_validation_is_atomic_and_catalogue_remains_fixed(self):
        inactive = Permission.objects.get(codename="delete_client")
        inactive.is_active = False
        inactive.save()
        selected = Permission.objects.get(codename="view_client")
        for body in (
            {"name": " "},
            {"name": "Bad", "codename": "123"},
            {"name": "Bad", "codename": "SYSTEM-USER"},
            {"name": "Bad", "codename": "STUDENT"},
            {"name": "Bad", "permissionIds": [999999]},
            {"name": "Bad", "permissionIds": [selected.pk, selected.pk]},
            {"name": "Bad", "permissionIds": [inactive.pk]},
            {"name": "Bad", "isSystemManaged": True},
            {"name": "Bad", "createdBy": self.admin.pk},
            {"name": "Bad", "permissions": []},
        ):
            result = self.client.post(ROLES, body, format="json")
            assert result.status_code == 400, result.data
        assert not UserRole.objects.filter(name="Bad").exists()
        assert (
            self.client.post(PERMISSIONS, {"name": "New capability"}, format="json").status_code
            == 405
        )
        catalogue = self.client.get(PERMISSIONS)
        assert catalogue.status_code == 200
        assert "ORGANIZATION_DETAILS" in {group["codename"] for group in catalogue.data}

    def test_internal_roles_and_stable_codes_cannot_be_changed(self):
        internal = UserRole.objects.get(codename="SYSTEM-USER")
        assert (
            self.client.patch(
                f"{ROLES}/{internal.pk}", {"name": "Hijacked"}, format="json"
            ).status_code
            == 400
        )
        assert (
            self.client.patch(
                f"{ROLES}/{internal.pk}", {"permissionIds": []}, format="json"
            ).status_code
            == 400
        )
        assert self.client.delete(f"{ROLES}/{internal.pk}").status_code == 409
        role_id = self.create_role(codename="custom_code").data["id"]
        assert UserRole.objects.get(pk=role_id).codename == "CUSTOM_CODE"
        response = self.client.patch(
            f"{ROLES}/{role_id}", {"codename": "OTHER_CODE"}, format="json"
        )
        assert response.status_code == 400

    def test_role_names_are_case_insensitively_unique_including_database(self):
        self.create_role(name="Accountant")
        response = self.client.post(
            ROLES, {"name": "accountant", "codename": "DIFFERENT"}, format="json"
        )
        assert response.status_code == 400
        with self.assertRaises(IntegrityError), transaction.atomic():
            UserRole.objects.bulk_create(
                [UserRole(name="ACCOUNTANT", codename="BYPASS", created_by=self.admin)]
            )

    def test_archive_role_guards_assignments_and_removes_it_from_picker(self):
        role_id = self.create_role().data["id"]
        role = UserRole.objects.get(pk=role_id)
        user = self.make_user("assigned-custom")
        user.roles.add(role)
        assert self.client.delete(f"{ROLES}/{role_id}").status_code == 409
        user.roles.remove(role)
        assert self.client.delete(f"{ROLES}/{role_id}").status_code == 204
        assert self.client.get(f"{ROLES}/{role_id}").status_code == 404
        assert role_id not in [
            item["id"]
            for item in self.client.get(f"{ROLES}?assignable=true&limit=0").data["results"]
        ]
        role.refresh_from_db()
        assert role.is_archived and not role.is_active
        assert role.history.first().history_user_id == self.admin.pk

    def test_custom_roles_cannot_delegate_user_management(self):
        staff = self.make_user("role-manager")
        self.grant(
            staff,
            "view_user",
            "edit_user",
            "view_user_role",
            "add_user_role",
            "edit_user_role",
            "delete_user",
        )
        target = self.make_user("other-user")
        login = self.authenticate(staff.username)
        assert "view_user_role" not in login["permissions"]
        base = f"{INTERNAL}/user-mod"
        for url in (ROLES, PERMISSIONS, f"{base}/users", f"{base}/users/{target.pk}"):
            assert self.client.get(url).status_code == 403
        assert (
            self.client.patch(
                f"{base}/users/{target.pk}", {"firstName": "Changed"}, format="json"
            ).status_code
            == 403
        )
        assert self.client.delete(f"{base}/users/{target.pk}").status_code == 403
        assert self.client.post(ROLES, {"name": "Denied"}, format="json").status_code == 403
        assert (
            self.client.patch(
                f"{base}/account/me", {"roles": [], "id": target.pk}, format="json"
            ).status_code
            == 400
        )
        assert (
            self.client.patch(
                f"{base}/account/me", {"firstName": "My name"}, format="json"
            ).status_code
            == 200
        )
        contact = self.client.get(f"{base}/staff-directory/{target.pk}").json()
        assert contact["username"] == target.username
        assert set(contact) == {
            "id",
            "username",
            "email",
            "firstName",
            "middleName",
            "lastName",
            "fullName",
        }
        assert (
            self.client.patch(f"{base}/staff-directory/{target.pk}", {}, format="json").status_code
            == 403
        )

    def test_dynamic_role_can_be_assigned_with_existing_user_api(self):
        role_id = self.create_role().data["id"]
        user = self.make_user("new-assignee")
        response = self.client.patch(
            f"{INTERNAL}/user-mod/users/{user.pk}", {"roles": [role_id]}, format="json"
        )
        assert response.status_code == 200, response.data
        assert user.roles.filter(pk=role_id).exists()

    def test_disabled_or_archived_roles_cannot_be_newly_assigned(self):
        user = self.make_user("unassigned-staff")
        role_id = self.create_role(isActive=False).data["id"]
        assert (
            self.client.patch(
                f"{INTERNAL}/user-mod/users/{user.pk}", {"roles": [role_id]}, format="json"
            ).status_code
            == 400
        )
        assert role_id not in [
            row["id"] for row in self.client.get(f"{ROLES}?assignable=true&limit=0").data["results"]
        ]
        assert self.client.delete(f"{ROLES}/{role_id}").status_code == 204
        assert (
            self.client.patch(
                f"{INTERNAL}/user-mod/users/{user.pk}", {"roles": [role_id]}, format="json"
            ).status_code
            == 400
        )

    def test_organization_and_role_ids_are_isolated_by_tenant(self):
        self.create_organization(name="First workspace")
        first_host = self.tenant.get_primary_domain().domain
        connection.set_schema_to_public()
        other = Tenant.objects.create(
            schema_name="test_core_other", name="Other workspace", subdomain="core-other"
        )
        Domain.objects.create(domain="core-other.test.localhost", tenant=other, is_primary=True)
        try:
            with schema_context(other.schema_name):
                admin = User.objects.create_superuser(
                    "otheradmin", "other@example.test", self.password
                )
                OrganizationDetails.objects.create(name="Second workspace", created_by=admin)
                UserRole.objects.create(
                    id=999999, name="Foreign role", codename="FOREIGN", created_by=admin
                )
                Permission.objects.create(
                    id=999999,
                    name="Foreign capability",
                    codename="foreign_capability",
                    permission_category=PermissionCategory.objects.first(),
                )
                token = admin.tokens["access"]
            assert self.client.get(ORG, HTTP_HOST=first_host).data["name"] == "First Workspace"
            assert self.client.get(f"{ROLES}/999999", HTTP_HOST=first_host).status_code == 404
            result = self.client.post(
                ROLES,
                {"name": "Cross tenant", "permissionIds": [999999]},
                format="json",
                HTTP_HOST=first_host,
            )
            assert result.status_code == 400
            assert self.client.get(ORG, HTTP_HOST="core-other.test.localhost").status_code == 401
            self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {token}")
            assert self.client.get(ORG, HTTP_HOST=first_host).status_code == 401
        finally:
            connection.set_schema_to_public()
            with connection.cursor() as cursor:
                cursor.execute("SET CONSTRAINTS ALL IMMEDIATE")
            other.delete(force_drop=True)
            connection.set_tenant(self.tenant)
