from datetime import timedelta
from decimal import Decimal
from unittest.mock import patch
from uuid import uuid4

from django.db import IntegrityError, connection, transaction
from django.utils import timezone
from django_tenants.utils import schema_context

from src.billing.models import Bill, BillLine, Payment
from src.catalog.models import Service, ServiceCategory
from src.core.models import OrganizationDetails
from src.crm.models import Client, Company
from src.engagements.models import Engagement
from src.user.models import Permission, User, UserRole
from tenants.models import Domain, Tenant
from tests.base import INTERNAL, TenantAPITestCase

BILLS = f"{INTERNAL}/billing/bills"
DISCOUNTS = f"{INTERNAL}/billing/discounts"
ENGAGEMENTS = f"{INTERNAL}/engagements/"


class BillingTests(TenantAPITestCase):
    def setUp(self):
        super().setUp()
        client = Client.objects.create(
            full_name="Bill contact", phone="9800000000", created_by=self.admin
        )
        self.company = Company.objects.create(
            owner=client, registered_name="Payer", company_type="NGO", created_by=self.admin
        )
        self.category = ServiceCategory.objects.create(name="Compliance", created_by=self.admin)
        self.service = Service.objects.create(
            name="Annual filing", category=self.category, created_by=self.admin
        )
        today = timezone.localdate()
        self.draft = {
            "requestKey": str(uuid4()),
            "companyId": self.company.pk,
            "issueDate": str(today - timedelta(days=2)),
            "dueDate": str(today - timedelta(days=1)),
            "items": [
                {
                    "serviceId": self.service.pk,
                    "description": "Filing",
                    "quantity": 2,
                    "firmFee": "100.25",
                    "govtFee": 10,
                },
                {"description": "Courier", "quantity": 1, "firmFee": 10, "govtFee": 0},
            ],
            "extraDiscountType": "FIXED",
            "extraDiscountValue": "0.45",
            "taxRate": 13,
        }
        self.payment = {
            "requestKey": str(uuid4()),
            "amount": "20.00",
            "method": "CASH",
            "paidOn": str(today),
        }
        self.rule = {
            "companyId": self.company.pk,
            "categoryId": self.category.pk,
            "type": "PERCENTAGE",
            "value": 10,
            "active": True,
        }
        self.authenticate_as_admin()

    def post(self, path, data, expected):
        r = self.client.post(path, data, format="json")
        assert r.status_code == expected, r.data
        return r.json()

    def test_billing_for_service_without_category(self):
        self.service.category = None
        self.service.save()
        rule_url = f"{DISCOUNTS}/{self.company.pk}"
        assert self.client.put(rule_url, self.rule, format="json").status_code == 200
        bill = self.post(BILLS, self.draft, 201)
        assert bill["amounts"]["standingDiscount"] == 0
        assert bill["items"][0]["categoryName"] == ""
        company_wide = {**self.rule, "categoryId": None}
        assert self.client.put(rule_url, company_wide, format="json").status_code == 200
        preview = self.post(f"{BILLS}/preview", self.draft, 200)
        assert preview["standingDiscount"] == 21.05

    def test_issue_preview_pay_and_replay(self):
        org = OrganizationDetails.objects.create(
            name="Original issuer", pan="999", created_by=self.admin
        )
        assert (
            self.client.put(f"{DISCOUNTS}/{self.company.pk}", self.rule, format="json").status_code
            == 200
        )
        preview = self.post(f"{BILLS}/preview", self.draft, 200)
        assert preview == {
            "firmSubtotal": 210.50,
            "govtSubtotal": 20,
            "standingDiscount": 20.05,
            "extraDiscount": 0.45,
            "taxableAmount": 190,
            "taxAmount": 24.70,
            "total": 234.70,
        }
        bill = self.post(BILLS, self.draft, 201)
        url = f"{BILLS}/{bill['id']}"
        assert bill["issuer"]["name"] == "Original Issuer"
        assert bill["amounts"] == preview
        assert bill["status"] == "OVERDUE"
        assert self.post(BILLS, self.draft, 200)["id"] == bill["id"]
        self.post(BILLS, {**self.draft, "notes": "Different bill"}, 409)
        assert (
            self.client.get(
                BILLS,
                {"search": bill["billNumber"], "status": "OVERDUE", "companyId": self.company.pk},
            ).json()["count"]
            == 1
        )
        self.post(url + "/payments", {**self.payment, "amount": "300"}, 409)
        paid = self.post(url + "/payments", self.payment, 200)
        assert paid["paidAmount"] == 20 and paid["balance"] == 214.70
        assert self.post(url + "/payments", self.payment, 200)["payments"] == paid["payments"]
        self.post(url + "/payments", {**self.payment, "amount": 10}, 409)
        self.post(url + "/void", {"reason": "Duplicate"}, 409)
        self.post(
            url + "/payments", {**self.payment, "requestKey": str(uuid4()), "amount": 214.70}, 200
        )
        assert self.client.delete(f"{INTERNAL}/crm/companies/{self.company.pk}").status_code == 409
        org.name = "Renamed issuer"
        org.save()
        current = self.client.get(url).json()
        assert current["status"] == "PAID" and current["issuer"]["name"] == "Original Issuer"
        assert current["payments"][0]["recordedBy"] == self.admin.username
        assert Payment.objects.count() == 2
        assert Bill.objects.get().history.first().history_user_id == self.admin.pk
        totals = self.client.get(BILLS + "/summary").json()
        assert totals["collected"] == totals["billed"] == 234.70
        assert totals["unpaidCount"] == totals["overdueAmount"] == totals["outstanding"] == 0

    def test_fixed_engagement_issues_one_discounted_bill_and_replays_safely(self):
        self.service.fee_type = self.service.govt_fee_type = "FIXED"
        self.service.firm_fee, self.service.govt_fee = Decimal("1500"), Decimal("125")
        self.service.save()
        self.client.put(f"{DISCOUNTS}/{self.company.pk}", self.rule, format="json")
        data = {
            "companyId": self.company.pk,
            "serviceId": self.service.pk,
            "status": "COMPLETED",
            "requestKey": str(uuid4()),
        }
        created = self.post(ENGAGEMENTS, data, 201)
        assert self.post(ENGAGEMENTS, data, 200)["id"] == created["id"]
        self.post(ENGAGEMENTS, {**data, "priority": "HIGH"}, 409)
        assert (
            self.client.patch(
                f"{ENGAGEMENTS}{created['id']}", {"priority": "HIGH"}, format="json"
            ).status_code
            == 200
        )
        bill = Bill.objects.get(engagement_id=created["id"])
        assert Bill.objects.count() == BillLine.objects.count() == 1
        assert bill.created_by == self.admin and not bill.is_draft
        assert bill.total == Decimal("1475.00")
        assert self.client.get(f"{BILLS}/{bill.pk}").json()["engagementId"] == created["id"]

    def test_engagement_draft_is_priceable_only_by_billing_staff(self):
        self.service.govt_fee_type = "BY_CAPITAL"
        self.service.save()
        role = UserRole.objects.create(
            codename="ENGAGEMENT_STAFF", name="Engagement staff", created_by=self.admin
        )
        role.permissions.set(
            Permission.objects.filter(codename__in=["add_company_service", "view_company_bill"])
        )
        user = self.make_user("engagementclerk", role.codename)
        self.authenticate(user.username)
        created = self.post(
            ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": self.service.pk}, 201
        )
        bill = self.client.get(BILLS, {"status": "DRAFT"}).json()["results"][0]
        assert bill["engagementId"] == created["id"]
        assert bill["issueDate"] is None
        assert bill["items"][0]["firmFee"] is bill["items"][0]["govtFee"] is None
        assert self.client.get(BILLS + "/summary").json()["billCount"] == 0
        url = f"{BILLS}/{bill['id']}"
        fees = {"firmFee": "125.50", "govtFee": "40"}
        self.post(url + "/issue", fees, 403)
        self.authenticate_as_admin()
        self.post(url + "/payments", self.payment, 409)
        self.post(url + "/void", {"reason": "Invalid"}, 409)
        self.post(url + "/issue", {"firmFee": 10}, 400)
        self.post(url + "/issue", {**fees, "govtFee": -1}, 400)
        issued = self.post(url + "/issue", fees, 200)
        assert issued["id"] == bill["id"] and issued["status"] == "UNPAID"
        assert issued["balance"] == 165.50
        self.post(url + "/issue", fees, 409)
        assert (
            Bill.objects.count() == 1
            and self.client.get(BILLS + "/summary").json()["billCount"] == 1
        )
        self.post(url + "/payments", self.payment, 200)

    def test_bill_line_failure_rolls_back_engagement_and_bill(self):
        with patch.object(BillLine, "save", side_effect=IntegrityError("failed line")):
            self.post(
                ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": self.service.pk}, 409
            )
        assert not Engagement.objects.exists() and not Bill.objects.exists()

    def test_draft_preserves_known_fees_and_remains_issuable_after_catalogue_archive(self):
        self.service.fee_type, self.service.firm_fee = "FIXED", Decimal("250")
        self.service.govt_fee_type = "VARIES"
        self.service.save()
        created = self.post(
            ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": self.service.pk}, 201
        )
        bill = Bill.objects.get(engagement_id=created["id"])
        assert bill.is_draft
        line = bill.items.get()
        assert line.firm_fee == Decimal("250") and line.govt_fee is None
        self.service.status = "ARCHIVED"
        self.service.save()
        self.post(f"{BILLS}/{bill.pk}/issue", {"firmFee": "250", "govtFee": "23"}, 200)
        assert self.client.get(BILLS + "/summary").json()["billed"] == 273

    def test_fully_discounted_engagement_does_not_create_receivables(self):
        self.service.fee_type, self.service.firm_fee = "FIXED", Decimal("150")
        self.service.save()
        self.client.put(
            f"{DISCOUNTS}/{self.company.pk}", {**self.rule, "value": 100}, format="json"
        )
        created = self.post(
            ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": self.service.pk}, 201
        )
        bill = self.client.get(BILLS).json()["results"][0]
        assert bill["engagementId"] == created["id"] and bill["status"] == "PAID"
        assert bill["amounts"]["standingDiscount"] == 150 and bill["balance"] == 0

    def test_unpaid_and_voided_bills_protect_the_company(self):
        company_url = f"{INTERNAL}/crm/companies/{self.company.pk}"
        bill = self.post(BILLS, self.draft, 201)
        self.assertEqual(self.client.delete(company_url).status_code, 409)
        self.post(f"{BILLS}/{bill['id']}/void", {"reason": "Correction"}, 200)
        service_url = f"{INTERNAL}/catalog/services/{self.service.pk}"
        assert self.client.get(service_url).json()["canDelete"] is False
        assert self.client.delete(service_url).status_code == 409
        self.assertEqual(self.client.delete(company_url).status_code, 409)
        self.assertEqual(self.client.get(company_url).status_code, 200)

    def test_validation_void_and_constraints(self):
        for change in [
            {"items": []},
            {"paidAmount": 100},
            {"items": [{**self.draft["items"][0], "quantity": 0}]},
            {"items": [{**self.draft["items"][0], "firmFee": "1.005"}]},
            {"companyId": 999999},
            {"dueDate": "2000-01-01"},
            {"extraDiscountType": "PERCENTAGE", "extraDiscountValue": 101},
            {"extraDiscountValue": 99999},
            {"taxRate": 101},
            {"items": [{**self.draft["items"][0], "serviceId": 999999}]},
        ]:
            self.post(BILLS, {**self.draft, **change}, 400)
        assert not Bill.objects.exists()
        bill = self.post(BILLS, self.draft, 201)
        url = f"{BILLS}/{bill['id']}"
        self.post(url + "/payments", {**self.payment, "paidOn": "2000-01-01"}, 400)
        self.post(url + "/void", {"reason": " "}, 400)
        self.post(url + "/void", {"reason": "Duplicate"}, 200)
        self.post(url + "/payments", self.payment, 409)
        assert self.client.get(url).json()["balance"] == 0
        assert self.client.get(BILLS + "/summary").json()["billCount"] == 0
        assert self.client.get(BILLS, {"status": "VOID"}).json()["count"] == 1
        assert (
            self.client.get(BILLS, {"fromDate": "2020-02-01", "toDate": "2020-01-01"}).status_code
            == 400
        )
        with self.assertRaises(IntegrityError), transaction.atomic():
            Bill.objects.update(paid_amount=1000)

    def test_granular_role_capabilities(self):
        bill = self.post(BILLS, self.draft, 201)
        url = f"{BILLS}/{bill['id']}"
        role = UserRole.objects.create(
            codename="BILLING_STAFF", name="Billing staff", created_by=self.admin
        )
        user = self.make_user("clerk", role.codename)
        self.authenticate(user.username)
        assert self.client.get(BILLS).status_code == 403

        def grant(code):
            role.permissions.set([Permission.objects.get(codename=code)])

        grant("view_company_bill")
        assert self.client.get(url).status_code == 200
        self.post(BILLS, self.draft, 403)
        self.post(url + "/payments", self.payment, 403)
        grant("manage_company_discount")
        assert self.client.get(BILLS).status_code == 403
        assert self.client.get(BILLS + "/options/companies").status_code == 200
        assert self.client.get(BILLS + "/options/services").status_code == 403
        assert (
            self.client.put(f"{DISCOUNTS}/{self.company.pk}", self.rule, format="json").status_code
            == 200
        )
        grant("add_company_bill")
        self.post(BILLS, {**self.draft, "requestKey": str(uuid4())}, 201)
        self.post(url + "/payments", self.payment, 403)
        grant("update_company_bill")
        self.post(url + "/payments", self.payment, 200)
        self.post(BILLS, self.draft, 403)

    def test_foreign_tenant_cannot_read_or_pay_a_bill(self):
        bill = self.post(BILLS, self.draft, 201)
        connection.set_schema_to_public()
        other = Tenant.objects.create(
            schema_name="billing_other", subdomain="billing-other", name="Other"
        )
        host = "billing-other.test.localhost"
        Domain.objects.create(domain=host, tenant=other, is_primary=True)
        try:
            with schema_context(other.schema_name):
                user = User.objects.create_superuser(
                    username="other", email="other@example.test", password=self.password
                )
                token = user.tokens["access"]
            assert self.client.get(BILLS, HTTP_HOST=host).status_code == 401
            self.client.credentials(HTTP_AUTHORIZATION=f"Bearer {token}")
            assert self.client.get(BILLS, HTTP_HOST=host).json()["count"] == 0
            assert self.client.get(f"{BILLS}/{bill['id']}", HTTP_HOST=host).status_code == 404
            assert (
                self.client.post(
                    f"{BILLS}/{bill['id']}/payments", self.payment, format="json", HTTP_HOST=host
                ).status_code
                == 404
            )
            assert (
                self.client.post(BILLS, self.draft, format="json", HTTP_HOST=host).status_code
                == 400
            )
        finally:
            connection.set_schema_to_public()
            with connection.cursor() as cursor:
                cursor.execute("SET CONSTRAINTS ALL IMMEDIATE")
            other.delete(force_drop=True)
            connection.set_tenant(self.tenant)
