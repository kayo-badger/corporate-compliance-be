from datetime import timedelta
from uuid import uuid4

from django.db import IntegrityError, connection, transaction
from django.utils import timezone
from django_tenants.utils import schema_context

from src.billing.models import Bill, Payment
from src.catalog.models import Service, ServiceCategory
from src.core.models import OrganizationDetails
from src.crm.models import Client, Company
from src.user.models import Permission, User, UserRole
from tenants.models import Domain, Tenant
from tests.base import INTERNAL, TenantAPITestCase

BILLS = f"{INTERNAL}/billing/bills"
DISCOUNTS = f"{INTERNAL}/billing/discounts"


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
