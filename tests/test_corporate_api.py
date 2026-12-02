"""Corporate REST APIs exercised through real tenant middleware and PostgreSQL."""

from decimal import Decimal

from django.core.exceptions import ValidationError
from django.db import IntegrityError, connection, transaction
from django.utils import timezone
from django_tenants.utils import schema_context

from src.billing.models import CompanyDiscount
from src.catalog.models import Service, ServiceCategory
from src.communications.models import Interaction
from src.crm.models import (
    Client,
    Company,
    CompanyCategory,
    CompanyLicence,
    CompanyLocation,
    CompanyNote,
    CompanyStakeholder,
    District,
)
from src.engagements.models import Engagement
from src.user.models import Permission, UserRole
from tenants.models import Domain, Tenant
from tests.base import INTERNAL, TenantAPITestCase

CRM = f"{INTERNAL}/crm"
CATALOG = f"{INTERNAL}/catalog"
ENGAGEMENTS = f"{INTERNAL}/engagements/"
COMMS = f"{INTERNAL}/communications"


class CorporateAPITests(TenantAPITestCase):
    @staticmethod
    def get_test_schema_name():
        return "test_corporate"

    @staticmethod
    def get_test_tenant_domain():
        return "corporate.test.localhost"

    @classmethod
    def setup_tenant(cls, tenant):
        tenant.name = "Corporate Test Workspace"
        tenant.subdomain = "corporate-test"
        return tenant

    def setUp(self):
        super().setUp()
        self.authenticate_as_admin()
        self.contact = Client.objects.create(
            full_name="Demo Client", phone="9800000000", created_by=self.admin
        )
        self.company = Company.objects.create(
            owner=self.contact,
            registered_name="Demo Company",
            company_type="PRIVATE_LIMITED",
            registration_no="REG-BASE",
            created_by=self.admin,
        )
        self.category = ServiceCategory.objects.create(name="Registration", created_by=self.admin)
        self.service = Service.objects.create(
            name="Company registration",
            category=self.category,
            fee_type="FIXED",
            firm_fee=Decimal("1000.25"),
            govt_fee_type="FIXED",
            govt_fee=Decimal("200.00"),
            created_by=self.admin,
        )

    def post(self, path, payload):
        response = self.client.post(path, payload, format="json")
        assert response.status_code == 201, response.data
        return response.data

    def patch(self, path, payload):
        response = self.client.patch(path, payload, format="json")
        assert response.status_code == 200, response.data
        return response.data

    def engagement(self, **overrides):
        payload = {"companyId": self.company.pk, "serviceId": self.service.pk}
        payload.update(overrides)
        return self.post(ENGAGEMENTS, payload)

    def test_company_category_crud_assignment_and_protection(self):
        path = f"{CRM}/company-categories"
        company = f"{CRM}/companies/{self.company.pk}"
        assert self.client.get(company).json()["categoryId"] is None
        for name in ("", "   ", "x" * 121):
            assert self.client.post(path, {"name": name}, format="json").status_code == 400
        category = self.post(path, {"name": "  it  "})
        pk = category["id"]
        detail = f"{path}/{pk}"
        assert category["name"] == "IT"
        assert self.client.post(path, {"name": "It"}, format="json").status_code == 400
        assert self.patch(company, {"categoryId": pk})["category_name"] == "IT"
        assert self.client.get(detail).json()["canDelete"] is False
        assert self.client.delete(detail).status_code == 409
        self.patch(detail, {"name": "Technology"})
        rows = self.client.get(f"{CRM}/companies", {"categoryId": pk}).json()["results"]
        assert [(row["id"], row["categoryName"]) for row in rows] == [
            (self.company.pk, "Technology")
        ]
        assert self.client.get(company + "/profile").json()["categoryName"] == "Technology"
        assert self.patch(company, {"categoryId": None})["category_id"] is None
        assert self.client.get(detail).json()["canDelete"] is True
        assert self.client.delete(detail).status_code == 204
        assert self.client.get(detail).status_code == 404
        assert self.client.patch(company, {"categoryId": pk}, format="json").status_code == 400

    def test_company_category_permissions(self):
        user = self.make_user("sector-reader", "STAFF")
        role = UserRole.objects.get(codename="STAFF")
        path = f"{CRM}/company-categories"
        self.authenticate(user.username)
        assert self.client.get(path).status_code == 403
        role.permissions.add(Permission.objects.get(codename="view_company_category"))
        assert self.client.get(path).status_code == 200
        assert self.client.post(path, {"name": "IT"}, format="json").status_code == 403

    def test_company_tax_numbers_are_exclusive_across_pan_and_vat(self):
        url = f"{CRM}/companies"
        number = "012345678"
        record = {
            "ownerId": self.contact.pk,
            "companyType": "PRIVATE_LIMITED",
            "registeredName": "Second company",
        }
        own = f"{url}/{self.company.pk}"
        self.patch(own, {"pan": number, "vat": number})
        self.patch(own, {"registeredName": "Renamed company"})
        for field in ("pan", "vat"):
            response = self.client.post(url, {**record, field: number}, format="json")
            assert response.status_code == 400
            assert field in response.data
        other = self.post(url, record)
        other_url = f"{url}/{other['id']}"
        self.patch(own, {"vat": ""})
        # Dropping one of two identical values still leaves the other reserved.
        for path in (other_url, f"{other_url}/profile"):
            response = self.client.patch(path, {"vat": number}, format="json")
            assert response.status_code == 400
            assert "vat" in response.data
        self.patch(own, {"pan": ""})
        self.patch(other_url, {"vat": number})
        assert self.client.delete(other_url).status_code == 204
        response = self.client.patch(own, {"pan": number}, format="json")
        assert response.status_code == 400
        assert "pan" in response.data

    def test_company_database_rejects_tax_duplicates_across_columns_atomically(self):
        self.company.pan = "012345678"
        self.company.save()
        other = Company.objects.create(
            owner=self.contact,
            registered_name="Other",
            company_type="PRIVATE_LIMITED",
            pan="987654321",
            created_by=self.admin,
        )
        with self.assertRaises(IntegrityError) as error, transaction.atomic():
            Company.objects.filter(pk=other.pk).update(pan="", vat=" 012345678 ")
        assert error.exception.__cause__.diag.constraint_name == "crm_company_vat_taken"
        other.refresh_from_db()
        assert (other.pan, other.vat) == ("987654321", "")
        with self.assertRaises(IntegrityError), transaction.atomic():
            Company.objects.filter(pk=self.company.pk).update(vat=other.pan)

    def test_clients_create_update_list_filter_and_audit(self):
        client = self.post(
            f"{CRM}/clients",
            {
                "fullName": " new contact ",
                "phone": "9800000001",
                "email": "new@example.com",
                "districtId": 1,
                "status": "PROSPECT",
            },
        )
        assert client["full_name"] == "New Contact"
        assert client["created_by"] == self.admin.pk
        updated = self.patch(
            f"{CRM}/clients/{client['id']}",
            {"fullName": "RAM BAHADUR", "status": "ACTIVE", "address": "near the old road"},
        )
        assert updated["updated_by"] == self.admin.pk
        result = self.client.get(
            f"{CRM}/clients", {"search": "new@example.com", "status": "ACTIVE", "limit": 1}
        ).data
        assert result["count"] == 1
        assert result["results"][0]["id"] == client["id"]
        saved = Client.objects.get(pk=client["id"])
        assert (
            saved.full_name
            == updated["full_name"]
            == saved.history.first().full_name
            == "Ram Bahadur"
        )
        assert saved.address == "near the old road"
        assert saved.history.count() == 2
        assert saved.history.first().history_user_id == self.admin.pk

    def test_client_validation_rejects_missing_name_bad_email_and_unknown_fields(self):
        for payload in [
            {"fullName": " ", "phone": "9800000000"},
            {"fullName": "Client", "phone": ""},
            {"fullName": "Client", "phone": "9800000000", "email": "invalid"},
            {"fullName": "Client", "phone": "9800000000", "inventedField": "value"},
        ]:
            response = self.client.post(f"{CRM}/clients", payload, format="json")
            assert response.status_code == 400, response.data

    def test_audit_fields_cannot_be_spoofed(self):
        response = self.client.post(
            f"{CRM}/clients",
            {"fullName": "Spoof", "phone": "9800000000", "createdBy": self.admin.pk},
            format="json",
        )
        assert response.status_code == 400
        assert "created_by" in response.data

    def test_reference_catalogue_has_the_77_districts(self):
        response = self.client.get(f"{CRM}/districts")
        assert response.status_code == 200
        assert len(response.data) == 77
        assert District.objects.get(pk=1).name == "Achham"

    def test_district_names_are_formatted_before_unique_validation(self):
        district = District.objects.create(name="new district")
        assert district.name == "New District"
        district.name = "western hills"
        district.save(update_fields=["name"])
        district.refresh_from_db()
        assert district.name == "Western Hills"
        with self.assertRaises(ValidationError):
            District.objects.create(name="WESTERN HILLS")

    def test_changing_another_field_keeps_imported_company_spelling_and_history(self):
        Company.objects.filter(pk=self.company.pk).update(registered_name="legacy spelling")
        updated = self.patch(
            f"{CRM}/companies/{self.company.pk}", {"contactPerson": "asha o\u2019neill"}
        )
        assert updated["registered_name"] == "legacy spelling"
        assert self.company.history.first().registered_name == "legacy spelling"
        assert updated["contact_person"] == "Asha O\u2019Neill"

        updated = self.patch(
            f"{CRM}/companies/{self.company.pk}",
            {
                "registeredName": "eSewa and partners pvt. ltd.",
                "registrationNo": "rEg-a42",
            },
        )
        assert updated["registered_name"] == "eSewa and Partners Pvt. Ltd."
        assert updated["registration_no"] == "rEg-a42"

        self.company.refresh_from_db()
        self.company.registered_name = "ABC TRADING PVT. LTD."
        self.company.save(update_fields=["registered_name"])
        self.company.refresh_from_db()
        assert self.company.registered_name == "ABC Trading Pvt. Ltd."

    def test_service_category_is_optional_on_create_and_edit(self):
        path = f"{CATALOG}/services"
        service = self.post(path, {"name": "Consulting"})
        assert service["category"] is None and service["category_id"] is None
        url = f"{path}/{service['id']}"
        self.patch(url, {"categoryId": self.category.pk})
        assert self.patch(url, {"description": "Updated"})["category"]["id"] == self.category.pk
        assert self.patch(url, {"categoryId": None})["category"] is None
        assert self.client.get(url).json()["categoryId"] is None
        assert self.client.patch(url, {"categoryId": 999999}, format="json").status_code == 400

    def test_service_name_formatting_preserves_business_acronyms_and_free_text(self):
        updated = self.patch(
            f"{CATALOG}/services/{self.service.pk}",
            {
                "name": "vat and pan filing for NGOs (कर दर्ता)",
                "description": "submit at the ward office",
            },
        )
        self.service.refresh_from_db()
        assert updated["name"] == self.service.name == "VAT and PAN Filing for NGOs (कर दर्ता)"
        assert self.service.description == "submit at the ward office"

    def test_clients_list_returns_owner_name_parts_and_username(self):
        self.patch(f"{CRM}/clients/{self.contact.pk}", {"relationshipOwnerId": self.admin.pk})
        url = f"{CRM}/clients"
        owner = self.client.get(url).json()["results"][0]["relationshipOwner"]
        assert owner["username"] == self.admin.username
        assert owner["fullName"] == ""
        self.admin.first_name, self.admin.middle_name, self.admin.last_name = "Maya", "Devi", "Rai"
        self.admin.save(update_fields=["first_name", "middle_name", "last_name"])
        owner = self.client.get(url).json()["results"][0]["relationshipOwner"]
        assert (owner["firstName"], owner["middleName"], owner["lastName"]) == (
            "Maya",
            "Devi",
            "Rai",
        )

    def test_staff_reference_must_be_active_and_setup_complete(self):
        user = self.make_user("inactive")
        user.is_active = False
        user.save(update_fields=["is_active"])
        response = self.client.patch(
            f"{CRM}/clients/{self.contact.pk}", {"relationshipOwnerId": user.pk}, format="json"
        )
        assert response.status_code == 400
        assert "relationship_owner_id" in response.data

    def test_company_create_patch_and_profile_include_child_records(self):
        company = self.post(
            f"{CRM}/companies",
            {
                "ownerId": self.contact.pk,
                "registeredName": "New Company",
                "companyType": "SOLE_PROPRIETORSHIP",
                "registrationNo": "REG-NEW",
            },
        )
        self.post(f"{CRM}/company-notes", {"companyId": company["id"], "content": "Initial note"})
        self.patch(
            f"{CRM}/companies/{company['id']}/profile",
            {
                "email": "office@example.com",
                "brandColors": ["#123456"],
                "paidUpCapital": "125000.50",
            },
        )
        profile = self.client.get(f"{CRM}/companies/{company['id']}/profile").data
        assert profile["email"] == "office@example.com"
        assert profile["paid_up_capital"] == "125000.50"
        assert len(profile["notes"]) == 1

    def test_company_rejects_duplicate_registration_bad_dates_and_capital(self):
        duplicate = self.client.post(
            f"{CRM}/companies",
            {
                "ownerId": self.contact.pk,
                "registeredName": "Duplicate",
                "companyType": "NGO",
                "registrationNo": "reg-base",
            },
            format="json",
        )
        assert duplicate.status_code == 400, duplicate.data
        for payload in [
            {"incorporationDate": "2999-01-01"},
            {"paidUpCapital": "-1"},
            {"registrationDateBs": "2082-13-99"},
            {"brandColors": ["red"]},
            {"websiteUrl": "javascript:alert(1)"},
            {"companyType": "UNKNOWN"},
        ]:
            response = self.client.patch(
                f"{CRM}/companies/{self.company.pk}", payload, format="json"
            )
            assert response.status_code == 400, response.data

    def test_company_locations_switch_primary_and_archive_retains_history(self):
        first = self.post(
            f"{CRM}/company-locations",
            {
                "companyId": self.company.pk,
                "municipalityWard": "Ward 1",
                "districtId": 1,
                "isPrimary": True,
            },
        )
        second = self.post(
            f"{CRM}/company-locations",
            {"companyId": self.company.pk, "municipalityWard": "Ward 2", "isPrimary": True},
        )
        assert not CompanyLocation.objects.get(pk=first["id"]).is_primary
        assert CompanyLocation.objects.get(pk=second["id"]).is_primary
        assert CompanyLocation.objects.get(pk=first["id"]).history.count() == 2
        assert self.client.delete(f"{CRM}/company-locations/{second['id']}").status_code == 204
        assert CompanyLocation.objects.get(pk=second["id"]).is_archived

    def test_company_child_cannot_be_moved_to_another_company(self):
        note = self.post(
            f"{CRM}/company-notes", {"companyId": self.company.pk, "content": "Private note"}
        )
        other = Company.objects.create(
            owner=self.contact, registered_name="Other", company_type="NGO", created_by=self.admin
        )
        response = self.client.patch(
            f"{CRM}/company-notes/{note['id']}", {"companyId": other.pk}, format="json"
        )
        assert response.status_code == 400

    def test_licences_and_stakeholders_have_live_unique_constraints(self):
        licence = {
            "companyId": self.company.pk,
            "name": "Trading licence",
            "number": "LIC-001",
            "expiryDateBs": "2085-01-01",
        }
        original = self.post(f"{CRM}/company-licences", licence)
        assert (
            self.client.post(f"{CRM}/company-licences", licence, format="json").status_code == 400
        )
        assert self.client.delete(f"{CRM}/company-licences/{original['id']}").status_code == 204
        self.post(f"{CRM}/company-licences", licence)
        stakeholder = {
            "companyId": self.company.pk,
            "clientId": self.contact.pk,
            "role": "DIRECTOR",
        }
        self.post(f"{CRM}/company-stakeholders", stakeholder)
        assert (
            self.client.post(f"{CRM}/company-stakeholders", stakeholder, format="json").status_code
            == 400
        )

    def test_archived_references_are_rejected_for_new_writes(self):
        client = Client.objects.create(
            full_name="Unused client", phone="9800000000", created_by=self.admin
        )
        url = f"{CRM}/clients/{client.pk}"
        assert self.client.get(url).json()["canDelete"] is True
        assert self.client.delete(url).status_code == 204
        result = self.client.post(
            f"{CRM}/companies",
            {"ownerId": client.pk, "registeredName": "Invalid parent", "companyType": "NGO"},
            format="json",
        )
        assert result.status_code == 400
        assert self.client.get(url).status_code == 404

    def test_client_delete_protects_all_linked_records(self):
        for model, fields in (
            (Company, {"registered_name": "Owned company", "company_type": "NGO"}),
            (CompanyStakeholder, {"company": self.company, "role": "DIRECTOR"}),
            (Interaction, {"channel": "CALL", "subject": "Review"}),
        ):
            with self.subTest(dependency=model.__name__):
                client = Client.objects.create(
                    full_name="Linked client", phone="9800000000", created_by=self.admin
                )
                parent = {"owner": client} if model is Company else {"client": client}
                linked = model.objects.create(created_by=self.admin, **parent, **fields)
                url = f"{CRM}/clients/{client.pk}"
                listing = self.client.get(f"{CRM}/clients", {"id": client.pk}).json()
                assert listing["results"][0]["canDelete"] is False
                assert self.client.delete(url).status_code == 409
                linked.is_archived = True
                linked.save()
                assert self.client.get(url).json()["canDelete"] is False
                assert self.client.delete(url).status_code == 409

    def test_catalogue_fee_validation_uses_the_effective_patch_state(self):
        invalid = self.client.patch(
            f"{CATALOG}/services/{self.service.pk}", {"firmFee": None}, format="json"
        )
        assert invalid.status_code == 400
        invalid = self.client.patch(
            f"{CATALOG}/services/{self.service.pk}", {"firmFee": "-1"}, format="json"
        )
        assert invalid.status_code == 400
        changed = self.patch(f"{CATALOG}/services/{self.service.pk}", {"feeType": "QUOTE"})
        assert changed["firm_fee"] is None
        assert (
            self.client.patch(
                f"{CATALOG}/services/{self.service.pk}", {"feeType": "FIXED"}, format="json"
            ).status_code
            == 400
        )
        self.patch(
            f"{CATALOG}/services/{self.service.pk}", {"feeType": "FIXED", "firmFee": "50.75"}
        )

    def test_catalogue_duration_validation(self):
        for payload in [
            {"typicalDurationMin": 10, "typicalDurationMax": 2, "typicalDurationUnit": "DAYS"},
            {"typicalDurationMin": 1},
            {"typicalDurationMin": 0, "typicalDurationUnit": "DAYS"},
        ]:
            assert (
                self.client.patch(
                    f"{CATALOG}/services/{self.service.pk}", payload, format="json"
                ).status_code
                == 400
            )

    def test_catalogue_names_are_case_insensitive_and_reusable_after_delete(self):
        assert (
            self.client.post(
                f"{CATALOG}/categories", {"name": "registration"}, format="json"
            ).status_code
            == 400
        )
        empty = self.post(f"{CATALOG}/categories", {"name": "Empty category"})
        assert self.client.delete(f"{CATALOG}/categories/{empty['id']}").status_code == 204
        self.post(f"{CATALOG}/categories", {"name": "EMPTY CATEGORY"})
        assert self.client.delete(f"{CATALOG}/categories/{self.category.pk}").status_code == 409

    def test_catalogue_archive_blocks_new_engagements_but_can_be_restored(self):
        assert self.client.post(f"{CATALOG}/services/{self.service.pk}/archive").status_code == 200
        response = self.client.post(
            ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": self.service.pk}, format="json"
        )
        assert response.status_code == 400
        assert self.client.post(f"{CATALOG}/services/{self.service.pk}/restore").status_code == 200
        self.engagement()

    def test_catalogue_reorder_is_validated_before_any_write(self):
        other = Service.objects.create(
            name="Second service", category=self.category, created_by=self.admin
        )
        result = self.client.post(
            f"{CATALOG}/services/reorder",
            {"orderedIds": [other.pk, self.service.pk]},
            format="json",
        )
        assert result.status_code == 200, result.data
        other.refresh_from_db()
        assert other.sort_order == 0
        self.service.refresh_from_db()
        assert self.service.sort_order == 1
        invalid = self.client.post(
            f"{CATALOG}/services/reorder", {"orderedIds": [self.service.pk, 999999]}, format="json"
        )
        assert invalid.status_code == 400
        self.service.refresh_from_db()
        assert self.service.sort_order == 1

    def test_engagement_board_reorders_relative_to_visible_cards(self):
        ids = [self.engagement(status="CANCELLED")["id"] for _ in range(4)]
        a, hidden, b, c = ids
        url = f"{ENGAGEMENTS}{c}/reorder"
        move = {"status": "CANCELLED", "anchorId": a, "placement": "before"}

        def board():
            query = {"status": "CANCELLED", "ordering": "board_position,start_date,id"}
            return [row["id"] for row in self.client.get(ENGAGEMENTS, query).json()["results"]]

        assert board() == ids
        assert self.client.post(url, move, format="json").status_code == 200
        assert board() == [c, a, hidden, b]
        assert Engagement.objects.get(pk=c).history.first().history_user_id == self.admin.pk
        move.update(anchorId=b, placement="after")
        assert self.client.post(url, move, format="json").status_code == 200
        assert board() == ids
        pending = self.engagement()["id"]
        for invalid in (c, pending, 999999):
            response = self.client.post(url, {**move, "anchorId": invalid}, format="json")
            assert response.status_code == 400
        assert board() == ids
        self.patch(f"{ENGAGEMENTS}{c}", {"status": "COMPLETED"})
        assert Engagement.objects.get(pk=c).board_position is None
        assert self.client.post(url, move, format="json").status_code == 409
        viewer = self.make_user("boardviewer", "SUPERVISOR")
        self.authenticate(viewer.username)
        assert self.client.post(f"{ENGAGEMENTS}{a}/reorder", move, format="json").status_code == 403

    def test_engagement_board_displays_assigned_staff_even_without_a_stored_full_name(self):
        staff = self.make_user("filing-officer")
        engagement = self.engagement(assignedStaffId=staff.pk)
        assert engagement["assigned_staff_name"] == staff.username
        staff.first_name, staff.last_name = "Maya", "Rai"
        staff.save(update_fields=["first_name", "last_name"])
        row = self.client.get(ENGAGEMENTS).json()["results"][0]
        assert (row["assignedStaffId"], row["assignedStaffName"]) == (staff.pk, "Maya Rai")
        cleared = self.patch(f"{ENGAGEMENTS}{engagement['id']}", {"assignedStaffId": None})
        assert cleared["assigned_staff_name"] is None

    def test_engagements_snapshot_fees_manage_completion_and_keep_history(self):
        record = self.engagement()
        assert record["agreed_fee"] == "1000.25"
        self.patch(f"{CATALOG}/services/{self.service.pk}", {"firmFee": "9000"})
        assert self.client.get(f"{ENGAGEMENTS}{record['id']}").data["agreed_fee"] == "1000.25"
        complete = self.patch(f"{ENGAGEMENTS}{record['id']}", {"status": "COMPLETED"})
        assert complete["completed_at"]
        reopened = self.patch(f"{ENGAGEMENTS}{record['id']}", {"status": "IN_PROGRESS"})
        assert reopened["completed_at"] is None
        assert Engagement.objects.get(pk=record["id"]).history.count() == 3

    def test_only_one_open_engagement_per_company_service(self):
        first = self.engagement()
        response = self.client.post(
            ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": self.service.pk}, format="json"
        )
        assert response.status_code == 400, response.data
        self.patch(f"{ENGAGEMENTS}{first['id']}", {"status": "CANCELLED"})
        self.engagement()

    def test_open_engagement_blocks_company_and_service_deletion(self):
        record = self.engagement()
        assert self.client.delete(f"{CRM}/companies/{self.company.pk}").status_code == 409
        assert self.client.delete(f"{CATALOG}/services/{self.service.pk}").status_code == 409
        self.patch(f"{ENGAGEMENTS}{record['id']}", {"status": "COMPLETED"})
        url = f"{CRM}/companies/{self.company.pk}"
        assert self.client.delete(url).status_code == 409
        self.patch(f"{ENGAGEMENTS}{record['id']}", {"status": "CANCELLED"})
        assert self.client.delete(url).status_code == 409
        assert self.client.delete(f"{ENGAGEMENTS}{record['id']}").status_code == 204
        service_url = f"{CATALOG}/services/{self.service.pk}"
        assert self.client.get(service_url).json()["canDelete"] is False
        assert self.client.delete(service_url).status_code == 409
        assert self.client.delete(url).status_code == 409
        assert self.client.get(url).status_code == 200
        self.company.is_archived = True
        with self.assertRaises(ValidationError):
            self.company.save()

    def test_company_with_only_its_own_tax_number_can_be_archived(self):
        url = f"{CRM}/companies/{self.company.pk}"
        self.patch(url, {"pan": "123456789"})
        assert self.client.get(url).json()["canDelete"] is True
        listing = self.client.get(f"{CRM}/companies", {"id": self.company.pk}).json()
        assert listing["results"][0]["canDelete"] is True
        assert self.client.delete(url).status_code == 204
        assert self.client.get(url).status_code == 404

    def test_company_list_detail_and_delete_agree_for_each_profile_dependency(self):
        for model, fields in (
            (CompanyLocation, {"municipality_ward": "Ward 1"}),
            (CompanyLicence, {"name": "Trading", "number": "A1"}),
            (CompanyStakeholder, {"client": self.contact, "role": "DIRECTOR"}),
            (CompanyNote, {"content": "Filing details"}),
            (CompanyDiscount, {"type": "FIXED", "value": 5}),
        ):
            with self.subTest(dependency=model.__name__):
                company = Company.objects.create(
                    owner=self.contact,
                    registered_name=model.__name__,
                    company_type="NGO",
                    created_by=self.admin,
                )
                record = model.objects.create(company=company, created_by=self.admin, **fields)
                url = f"{CRM}/companies/{company.pk}"
                listing = self.client.get(f"{CRM}/companies", {"id": company.pk}).json()
                assert listing["results"][0]["canDelete"] is False
                assert self.client.get(url).json()["canDelete"] is False
                assert self.client.delete(url).status_code == 409
                record.is_archived = True
                record.save()
                assert self.client.get(f"{url}/profile").json()["canDelete"] is False
                assert self.client.delete(url).status_code == 409

    def test_unreferenced_service_can_be_deleted(self):
        listing = self.client.get(f"{CATALOG}/services", {"id": self.service.pk}).json()
        assert listing["results"][0]["canDelete"] is True
        url = f"{CATALOG}/services/{self.service.pk}"
        assert self.client.delete(url).status_code == 204
        assert self.client.get(url).status_code == 404

    def test_invalid_engagement_completion_is_rejected(self):
        record = self.engagement(startDate="2999-01-01")
        assert (
            self.client.patch(
                f"{ENGAGEMENTS}{record['id']}", {"status": "COMPLETED"}, format="json"
            ).status_code
            == 400
        )
        assert (
            self.client.patch(
                f"{ENGAGEMENTS}{record['id']}",
                {"completedAt": timezone.now().isoformat()},
                format="json",
            ).status_code
            == 400
        )

    def test_enquiries_and_interactions_cover_the_communication_workflow(self):
        enquiry = self.post(
            f"{COMMS}/enquiries",
            {
                "contactName": "Prospect",
                "contactEmail": "prospect@example.com",
                "contactPhone": "9800000000",
                "serviceId": self.service.pk,
            },
        )
        approved = self.patch(
            f"{COMMS}/enquiries/{enquiry['id']}",
            {"status": "APPROVED", "description": "Approved after review"},
        )
        assert approved["status"] == "APPROVED"
        service_url = f"{CATALOG}/services/{self.service.pk}"
        assert self.client.get(service_url).json()["canDelete"] is False
        assert self.client.delete(service_url).status_code == 409
        interaction = self.post(
            f"{COMMS}/interactions",
            {
                "clientId": self.contact.pk,
                "channel": "CALL",
                "subject": "Discussed registration",
                "followUpDate": "2026-01-01",
            },
        )
        assert interaction["client_name"] == self.contact.full_name
        listing = self.client.get(
            f"{COMMS}/interactions", {"clientId": self.contact.pk, "channel": "CALL"}
        ).data
        assert listing["count"] == 1
        assert self.client.delete(f"{COMMS}/interactions/{interaction['id']}").status_code == 204
        assert Interaction.objects.get(pk=interaction["id"]).is_archived

    def test_communications_reject_invalid_contacts_relations_and_statuses(self):
        for payload in [
            {
                "contactName": "Prospect",
                "contactEmail": "bad",
                "contactPhone": "9800000000",
                "serviceId": self.service.pk,
            },
            {
                "contactName": "Prospect",
                "contactEmail": "p@example.com",
                "contactPhone": "9800000000",
                "serviceId": 999999,
            },
            {
                "contactName": "Prospect",
                "contactEmail": "p@example.com",
                "contactPhone": "9800000000",
                "serviceId": self.service.pk,
                "status": "INVALID",
            },
        ]:
            assert self.client.post(f"{COMMS}/enquiries", payload, format="json").status_code == 400
        assert (
            self.client.post(
                f"{COMMS}/interactions",
                {"clientId": self.contact.pk, "channel": "FAX", "subject": "Invalid channel"},
                format="json",
            ).status_code
            == 400
        )

    def test_filter_validation_and_pagination(self):
        assert self.client.get(f"{CRM}/clients", {"relationshipOwnerId": "abc"}).status_code == 400
        assert (
            self.client.get(
                f"{CRM}/clients", {"fromDate": "2026-12-31", "toDate": "2026-01-01"}
            ).status_code
            == 400
        )
        assert self.client.get(f"{CRM}/clients", {"fromDate": "not-a-date"}).status_code == 400
        assert self.client.get(f"{CRM}/clients", {"limit": 0}).data["count"] == 1

    def test_normal_staff_need_read_and_write_capabilities(self):
        user = self.make_user("caseworker")
        self.authenticate(user.username)
        for path in [
            f"{CRM}/clients",
            f"{CRM}/companies",
            f"{CATALOG}/services",
            ENGAGEMENTS,
            f"{COMMS}/enquiries",
            f"{COMMS}/interactions",
        ]:
            assert self.client.get(path).status_code == 403, path
        role = UserRole.objects.create(
            name="Client reader", codename="CLIENT-READER", created_by=self.admin
        )
        role.permissions.add(Permission.objects.get(codename="view_client"))
        user.roles.add(role)
        assert self.client.get(f"{CRM}/clients").status_code == 200
        assert (
            self.client.post(
                f"{CRM}/clients", {"fullName": "Unauthorized", "phone": "9800000000"}, format="json"
            ).status_code
            == 403
        )
        assert self.client.get(f"{CRM}/companies").status_code == 403

    def test_disabled_and_temporary_accounts_cannot_use_corporate_apis(self):
        user = self.make_user("disabled", "STAFF")
        self.authenticate(user.username)
        user.is_active = False
        user.save(update_fields=["is_active"])
        assert self.client.get(f"{CRM}/clients").status_code == 401
        self.authenticate_as_admin()
        self.admin.must_change_password = True
        self.admin.save(update_fields=["must_change_password"])
        assert self.client.get(f"{CRM}/clients").status_code == 403

    def test_audit_trail_includes_archived_records_and_actor(self):
        self.patch(f"{CRM}/clients/{self.contact.pk}", {"phone": "9800000099"})
        response = self.client.get(
            f"{INTERNAL}/audit-mod/trail", {"resource": "client", "object": self.contact.pk}
        )
        assert response.status_code == 200, response.data
        assert response.data["count"] == 2
        assert response.data["results"][0]["actor"]["id"] == self.admin.pk

    def test_database_constraints_reject_duplicate_open_engagements(self):
        self.engagement()
        try:
            with transaction.atomic():
                # bulk_create intentionally bypasses model validation to prove
                # the database independently enforces this invariant.
                Engagement.objects.bulk_create(
                    [Engagement(company=self.company, service=self.service, created_by=self.admin)]
                )
        except IntegrityError:
            pass
        else:
            raise AssertionError("Database accepted a duplicate open engagement")

    def test_model_validation_applies_outside_the_api(self):
        self.service.firm_fee = Decimal("-1")
        try:
            self.service.save()
        except ValidationError:
            pass
        else:
            raise AssertionError("Model accepted a negative fee")

    def test_tenant_jwt_and_guessed_foreign_ids_do_not_cross_schema_boundaries(self):
        # A second, fully migrated schema tests the real Host/JWT boundary.
        first_host = self.tenant.get_primary_domain().domain
        connection.set_schema_to_public()
        other = Tenant.objects.create(
            schema_name="test_corporate_other",
            name="Other Corporate Workspace",
            subdomain="corporate-other",
        )
        Domain.objects.create(
            domain="corporate-other.test.localhost", tenant=other, is_primary=True
        )
        try:
            with schema_context(other.schema_name):
                from src.user.models import User

                other_admin = User.objects.create_superuser(
                    username="otheradmin", email="other@example.com", password=self.password
                )
                foreign = Client.objects.create(
                    id=999999,
                    full_name="Other workspace only",
                    phone="9800000000",
                    created_by=other_admin,
                )
                foreign_id = foreign.pk
                foreign_category = CompanyCategory.objects.create(
                    id=999999, name="Private industry", created_by=other_admin
                )
                other_token = other_admin.tokens["access"]
            denied = self.client.get(f"{CRM}/clients", HTTP_HOST="corporate-other.test.localhost")
            assert denied.status_code == 401, denied.data
            assert (
                self.client.get(f"{CRM}/clients/{foreign_id}", HTTP_HOST=first_host).status_code
                == 404
            )
            result = self.client.post(
                f"{CRM}/companies",
                {"ownerId": foreign_id, "registeredName": "Cross tenant", "companyType": "NGO"},
                format="json",
                HTTP_HOST=first_host,
            )
            assert result.status_code == 400
            assert (
                self.client.get(
                    f"{CRM}/company-categories/{foreign_category.pk}", HTTP_HOST=first_host
                ).status_code
                == 404
            )
            assert (
                self.client.patch(
                    f"{CRM}/companies/{self.company.pk}",
                    {"categoryId": foreign_category.pk},
                    format="json",
                    HTTP_HOST=first_host,
                ).status_code
                == 400
            )
            self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {other_token}")
            assert self.client.get(f"{CRM}/clients", HTTP_HOST=first_host).status_code == 401
        finally:
            connection.set_schema_to_public()
            # TestCase defers FK checks until rollback; resolve those events
            # before PostgreSQL can drop the second tenant's schema.
            with connection.cursor() as cursor:
                cursor.execute("SET CONSTRAINTS ALL IMMEDIATE")
            other.delete(force_drop=True)
            connection.set_tenant(self.tenant)

    def test_company_profile_respects_related_resource_permissions(self):
        self.post(f"{CRM}/company-notes", {"companyId": self.company.pk, "content": "Private note"})
        user = self.make_user("profile-reader", "STAFF")
        self.authenticate(user.username)
        response = self.client.get(f"{CRM}/companies/{self.company.pk}/profile")
        assert response.status_code == 200
        assert response.data["registered_name"] == self.company.registered_name
        for field in ("notes", "locations", "licences", "stakeholders"):
            assert field not in response.data
        assert self.client.get(f"{CRM}/company-notes").status_code == 403

    def test_licence_expiry_filters_validate_bs_dates_and_range(self):
        for query in (
            {"expiryFrom": "invalid"},
            {"expiryTo": "2082-13-01"},
            {"expiryFrom": "2083-01-01", "expiryTo": "2082-01-01"},
        ):
            assert self.client.get(f"{CRM}/company-licences", query).status_code == 400
        assert (
            self.client.get(f"{CRM}/company-licences", {"expiryFrom": "2082-01-01"}).status_code
            == 200
        )

    def test_completed_engagement_cannot_reopen_on_legacy_archived_company(self):
        engagement = self.engagement(status="COMPLETED")
        # Reproduce a company archived under the previous deletion policy.
        Company.objects.filter(pk=self.company.pk).update(is_archived=True, is_active=False)
        result = self.client.patch(
            f"{ENGAGEMENTS}{engagement['id']}", {"status": "IN_PROGRESS"}, format="json"
        )
        assert result.status_code == 400
        assert Engagement.objects.get(pk=engagement["id"]).status == "COMPLETED"

    def test_follow_up_range_filters_include_overdue_work_and_validate_dates(self):
        item = self.post(
            f"{COMMS}/interactions",
            {
                "clientId": self.contact.pk,
                "channel": "CALL",
                "subject": "Overdue",
                "followUpDate": "2024-01-01",
            },
        )
        result = self.client.get(
            f"{COMMS}/interactions", {"followUpFrom": "2024-01-01", "followUpTo": "2024-01-01"}
        )
        assert [row["id"] for row in result.data["results"]] == [item["id"]]
        for query in (
            {"followUpFrom": "invalid"},
            {"followUpFrom": "2025-01-01", "followUpTo": "2024-01-01"},
        ):
            assert self.client.get(f"{COMMS}/interactions", query).status_code == 400
