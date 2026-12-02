from datetime import UTC, date, datetime, timedelta
from decimal import Decimal
from unittest.mock import patch
from uuid import uuid4

from django.db import IntegrityError, connection, transaction
from django.db.migrations.loader import MigrationLoader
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
                    "discountAmount": "0.45",
                },
                {"description": "Courier", "quantity": 1, "firmFee": 10, "govtFee": 0},
            ],
            "extraDiscountType": "FIXED",
            "extraDiscountValue": "0",
            "taxRate": 13,
        }
        self.payment = {
            "requestKey": str(uuid4()),
            "amount": "20.00",
            "method": "CASH",
            "paidOn": str(today),
        }
        self.authenticate_as_admin()

    def post(self, path, data, expected):
        r = self.client.post(path, data, format="json")
        assert r.status_code == expected, r.data
        return r.json()

    def summary_bill(self, issued, due=None):
        return self.post(
            BILLS,
            {
                **self.draft,
                "requestKey": str(uuid4()),
                "issueDate": str(issued),
                "dueDate": str(due) if due else None,
                "taxRate": 0,
                "items": [
                    {
                        "description": "Filing",
                        "quantity": 1,
                        "firmFee": "60.25",
                        "govtFee": 0,
                        "discountAmount": "10.25",
                    },
                    {"description": "Courier", "quantity": 1, "firmFee": "40.25", "govtFee": 0},
                ],
            },
            201,
        )

    @patch("src.billing.services.timezone.localdate", return_value=date(2026, 3, 4))
    def test_summary_periods_reconcile_without_multiplying_lines_or_payments(self, _today):
        today = date(2026, 3, 4)
        issued = [today, date(2026, 3, 2), date(2026, 3, 1), date(2026, 1, 1), date(2025, 12, 31)]
        bills = [self.summary_bill(day, day) for day in issued]
        for bill, amounts in zip(
            bills, [("10.10", "20.15"), ("90.25",), ("15.50",), (), ()], strict=True
        ):
            for amount in amounts:
                self.post(
                    f"{BILLS}/{bill['id']}/payments",
                    {
                        **self.payment,
                        "requestKey": str(uuid4()),
                        "paidOn": str(today),
                        "amount": amount,
                    },
                    200,
                )
        # All bills have two lines and identical totals. Neither joins nor DISTINCT sums are valid.
        for period, count, collected, overdue_count, overdue_amount, unpaid in [
            ("today", 1, "30.25", 0, "0", 1),
            ("week", 2, "120.50", 0, "0", 1),
            ("month", 3, "136.00", 1, "74.75", 2),
            ("year", 4, "136.00", 2, "165.00", 3),
            ("total", 5, "136.00", 3, "255.25", 4),
        ]:
            with self.subTest(period=period):
                response = self.client.get(BILLS + "/summary", {"period": period})
                assert response.status_code == 200
                totals = response.json()
                billed = Decimal("90.25") * count
                assert totals == {
                    "billCount": count,
                    "billed": float(billed),
                    "collected": float(collected),
                    "outstanding": float(billed - Decimal(collected)),
                    "discounts": float(Decimal("10.25") * count),
                    "unpaidCount": unpaid,
                    "overdueCount": overdue_count,
                    "overdueAmount": float(overdue_amount),
                }
        assert (
            self.client.get(BILLS + "/summary").json()
            == self.client.get(BILLS + "/summary", {"period": "total"}).json()
        )

    def test_summary_empty_exclusions_and_invalid_periods(self):
        today = timezone.localdate()
        void = self.summary_bill(today)
        self.post(f"{BILLS}/{void['id']}/void", {"reason": "Duplicate"}, 200)
        archived = Bill.objects.get(pk=self.summary_bill(today)["id"])
        archived.is_archived, archived.updated_by = True, self.admin
        archived.save()
        self.post(ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": self.service.pk}, 201)
        assert Bill.objects.filter(is_draft=True).exists()
        for period in ("today", "week", "month", "year", "total"):
            totals = self.client.get(BILLS + "/summary", {"period": period})
            assert totals.status_code == 200
            assert set(totals.json().values()) == {0}
        for period in ("", "yesterday", "TODAY"):
            response = self.client.get(BILLS + "/summary", {"period": period})
            assert response.status_code == 400 and "period" in response.json()

    def test_summary_uses_kathmandu_midnight_and_calendar_boundaries(self):
        self.summary_bill(date(2025, 12, 31))
        self.summary_bill(date(2026, 1, 1))
        # Still December 31 in UTC, already January 1 in Kathmandu.
        with patch(
            "django.utils.timezone.now", return_value=datetime(2025, 12, 31, 18, 15, tzinfo=UTC)
        ):
            for period, count in [
                ("today", 1),
                ("week", 2),
                ("month", 1),
                ("year", 1),
                ("total", 2),
            ]:
                response = self.client.get(BILLS + "/summary", {"period": period})
                assert response.status_code == 200
                assert response.json()["billCount"] == count
        # An issue date after the selected 'today' must not enter a bounded period.
        with patch(
            "django.utils.timezone.now", return_value=datetime(2025, 12, 31, 18, 14, tzinfo=UTC)
        ):
            assert self.client.get(BILLS + "/summary", {"period": "today"}).json()["billCount"] == 1

    def test_billing_for_service_without_category(self):
        self.service.category = None
        self.service.save()
        bill = self.post(BILLS, self.draft, 201)
        assert bill["amounts"]["standingDiscount"] == 0
        assert bill["items"][0]["categoryName"] == ""

    def test_suggested_due_date_and_manual_override(self):
        self.service.typical_duration_unit = "HOURS"
        self.service.typical_duration_max = 4
        self.service.save()
        weekly = Service.objects.create(
            name="Weekly review",
            typical_duration_unit="WEEKS",
            typical_duration_max=2,
            created_by=self.admin,
        )
        unknown = Service.objects.create(name="No estimate", created_by=self.admin)
        today = timezone.localdate()

        def create(services, **dates):
            return self.post(
                ENGAGEMENTS,
                {
                    "companyId": self.company.pk,
                    "items": [{"serviceId": s.pk} for s in services],
                    "status": "CANCELLED",
                    **dates,
                },
                201,
            )

        hourly = create([self.service])
        assert hourly["startDate"] == str(today) and hourly["dueDate"] == str(
            today + timedelta(days=1)
        )
        start = today + timedelta(days=3)
        mixed = create([self.service, weekly], startDate=str(start))
        assert mixed["dueDate"] == str(start + timedelta(weeks=2))
        assert create([weekly, unknown])["dueDate"] is None
        assert create([weekly], dueDate=None)["dueDate"] is None
        assert create([weekly], dueDate=str(start))["dueDate"] == str(start)
        assert create([unknown], dueDate=str(start))["dueDate"] == str(start)
        assert create([weekly], startDate=str(today - timedelta(days=30)))["dueDate"] is None
        assert self.post(ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": weekly.pk}, 201)[
            "dueDate"
        ] == str(today + timedelta(weeks=2))
        self.service.typical_duration_unit, self.service.typical_duration_max = "MONTHS", 1
        assert self.service.delivery_date(date(2028, 1, 31)) == date(2028, 2, 29)
        self.service.typical_duration_unit, self.service.typical_duration_max = "HOURS", 25
        assert self.service.delivery_date(today) == today + timedelta(days=2)

    def test_standalone_bill_defaults_dates_and_replays_after_a_catalogue_edit(self):
        self.service.typical_duration_unit, self.service.typical_duration_max = "DAYS", 3
        self.service.save()
        payload = {
            key: value for key, value in self.draft.items() if key not in {"issueDate", "dueDate"}
        }
        payload["items"] = [payload["items"][0]]
        today = timezone.localdate()
        bill = self.post(BILLS, payload, 201)
        assert bill["issueDate"] == str(today) and bill["dueDate"] == str(today + timedelta(days=3))
        self.service.typical_duration_max = 7
        self.service.save()
        assert self.post(BILLS, payload, 200) == bill

    def test_engagement_service_lines_and_manual_tax(self):
        first = self.service
        first.fee_type, first.firm_fee = "FIXED", Decimal("33.35")
        first.save()
        second = Service.objects.create(
            name="Renewal", fee_type="FIXED", firm_fee=100, created_by=self.admin
        )
        payload = {
            "companyId": self.company.pk,
            "requestKey": str(uuid4()),
            "items": [
                {
                    "serviceId": first.pk,
                    "quantity": 3,
                    "discountType": "PERCENTAGE",
                    "discountValue": 10,
                },
                {"serviceId": second.pk, "quantity": 2, "discountValue": 15},
            ],
            "estimatedTax": "25.01",
            "dueDate": str(timezone.localdate()),
            "extraNotes": "Deposit included",
        }
        stale = [{**payload["items"][0], "expectedUnitFee": "30.00"}, payload["items"][1]]
        self.post(ENGAGEMENTS, {**payload, "items": stale}, 409)
        assert not Engagement.objects.exists() and not Bill.objects.exists()
        row = self.post(ENGAGEMENTS, payload, 201)
        assert self.post(ENGAGEMENTS, payload, 200)["id"] == row["id"]
        assert len(row["serviceLines"]) == 2 and second.name in row["serviceName"]
        bill = self.client.get(BILLS).json()["results"][0]
        assert row["billId"] == bill["id"]
        assert self.client.get(ENGAGEMENTS).json()["results"][0]["billId"] == bill["id"]
        assert bill["usesEstimatedTax"] and bill["amounts"]["total"] == 300.05
        assert [item["discountAmount"] for item in bill["items"]] == [10.01, 15]
        assert bill["amounts"]["extraDiscount"] == 25.01 and bill["amounts"]["taxAmount"] == 25.01
        assert bill["notes"] == payload["extraNotes"] and bill["dueDate"] == payload["dueDate"]
        assert self.client.get(ENGAGEMENTS, {"serviceId": second.pk}).json()["count"] == 1
        self.post(ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": second.pk}, 400)
        assert Bill.objects.count() == Engagement.objects.count() == 1
        detail = f"{ENGAGEMENTS}{row['id']}"
        assert self.client.patch(detail, {"status": "COMPLETED"}, format="json").status_code == 200
        self.post(ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": second.pk}, 201)
        assert self.client.patch(detail, {"status": "PENDING"}, format="json").status_code == 400
        assert Engagement.objects.get(pk=row["id"]).status == "COMPLETED"

    def test_mixed_service_draft_preserves_lines_and_estimated_tax_on_issue(self):
        fixed = Service.objects.create(
            name="Fixed", fee_type="FIXED", firm_fee=20, created_by=self.admin
        )
        payload = {
            "companyId": self.company.pk,
            "items": [
                {"serviceId": fixed.pk, "discountValue": 2},
                {"serviceId": self.service.pk, "quantity": 2},
            ],
            "estimatedTax": 7,
        }
        for invalid in (
            [{"serviceId": fixed.pk, "discountValue": 21}],
            [{"serviceId": fixed.pk}] * 2,
            [{"serviceId": fixed.pk, "quantity": 0}],
            [{"serviceId": 999999}],
        ):
            self.post(ENGAGEMENTS, {**payload, "items": invalid}, 400)
        assert not Engagement.objects.exists() and not Bill.objects.exists()
        self.post(ENGAGEMENTS, payload, 201)
        bill = self.client.get(BILLS).json()["results"][0]
        assert bill["status"] == "DRAFT"
        url = f"{BILLS}/{bill['id']}/issue"
        self.post(url, {"items": []}, 400)
        issued = self.post(
            url,
            {
                "items": [
                    {
                        "id": bill["items"][1]["id"],
                        "firmFee": 30,
                        "discountValue": 5,
                        "discountType": "PERCENTAGE",
                    }
                ]
            },
            200,
        )
        assert issued["amounts"]["total"] == 82 and issued["amounts"]["extraDiscount"] == 5

    def test_revise_unpaid_engagement_bill_updates_card_and_protects_payments(self):
        primary = Service.objects.create(
            name="Original filing", fee_type="FIXED", firm_fee=100, created_by=self.admin
        )
        other = Service.objects.create(
            name="Renewal", fee_type="FIXED", firm_fee=50, created_by=self.admin
        )
        new = Service.objects.create(
            name="Review", fee_type="FIXED", firm_fee=80, created_by=self.admin
        )

        def create(*services):
            return self.post(
                ENGAGEMENTS,
                {
                    "companyId": self.company.pk,
                    "items": [{"serviceId": service.pk} for service in services],
                },
                201,
            )

        engagement = create(primary, other)
        conflicting = create(new)
        url = f"{BILLS}/{engagement['billId']}"
        before = self.client.get(url).json()
        old, keep = before["items"]
        revision = {
            "updatedAt": before["updatedAt"],
            "estimatedTax": "10.50",
            "items": [
                {"id": keep["id"], "quantity": 2, "firmFee": "75.00", "discountAmount": 25},
                {"serviceId": new.pk, "quantity": 1, "firmFee": 80, "discountAmount": 5},
            ],
        }

        def revise(payload, expected):
            return self.post(url + "/revise", payload, expected)

        revise(revision, 400)
        assert self.client.get(url).json() == before
        self.client.patch(
            f"{ENGAGEMENTS}{conflicting['id']}", {"status": "COMPLETED"}, format="json"
        )
        wrong_id = self.client.get(f"{BILLS}/{conflicting['billId']}").json()["items"][0]["id"]
        revise({**revision, "items": [{**revision["items"][0], "id": wrong_id}]}, 400)
        result = revise(revision, 200)
        assert result["billNumber"] == before["billNumber"]
        assert result["amounts"]["total"] == 210.5 and result["balance"] == 210.5
        assert result["items"][0]["id"] == keep["id"] and len(result["items"]) == 2
        archived = BillLine.objects.get(pk=old["id"])
        assert archived.is_archived and archived.updated_by_id == self.admin.pk
        assert BillLine.objects.get(pk=keep["id"]).history.count() == 2
        assert (
            self.client.get(f"{ENGAGEMENTS}{engagement['id']}").json()["serviceName"]
            == "Renewal, Review"
        )
        assert self.client.get(ENGAGEMENTS, {"serviceId": primary.pk}).json()["count"] == 0
        assert self.client.get(ENGAGEMENTS, {"search": primary.name}).json()["count"] == 0
        assert self.client.get(ENGAGEMENTS, {"search": other.name}).json()["count"] == 1
        create(primary)
        revise(revision, 409)
        self.post(url + "/payments", self.payment, 200)
        current = self.client.get(url).json()
        revise({**revision, "updatedAt": current["updatedAt"]}, 409)
        assert self.client.get(url).json() == current

    def test_revise_historical_unpaid_bill_preserves_snapshot_and_recorded_discounts(self):
        bill = self.post(BILLS, self.draft, 201)
        stored = Bill.objects.get(pk=bill["id"])
        stored.standing_discount_type = "FIXED"
        stored.standing_discount = stored.standing_discount_value = Decimal("5")
        stored.taxable_amount -= 5
        stored.tax_amount -= Decimal("0.65")
        stored.total -= Decimal("5.65")
        stored.save()
        url = f"{BILLS}/{stored.pk}"
        bill = self.client.get(url).json()
        payload = {
            "updatedAt": bill["updatedAt"],
            "taxRate": 10,
            "items": [
                {
                    "id": item["id"],
                    "quantity": item["quantity"],
                    "firmFee": item["firmFee"],
                    "discountAmount": item["discountAmount"],
                }
                for item in bill["items"]
            ],
        }
        role = UserRole.objects.create(
            codename="BILL_VIEWER", name="Bill viewer", created_by=self.admin
        )
        role.permissions.set(Permission.objects.filter(codename="view_company_bill"))
        viewer = self.make_user("billviewer", role.codename)
        self.authenticate(viewer.username)
        self.post(url + "/revise", payload, 403)
        self.authenticate_as_admin()
        edited = self.post(url + "/revise", payload, 200)
        assert edited["amounts"]["total"] == 245.56 and edited["amounts"]["govtSubtotal"] == 20
        assert (
            edited["amounts"]["standingDiscount"] == 5
            and edited["amounts"]["extraDiscount"] == 0.45
        )
        assert edited["issuer"] == bill["issuer"] and edited["issueDate"] == bill["issueDate"]
        self.post(url + "/void", {"reason": "Cancelled"}, 200)
        self.post(
            url + "/revise", {**payload, "updatedAt": self.client.get(url).json()["updatedAt"]}, 409
        )

    def test_issue_preview_pay_and_replay(self):
        org = OrganizationDetails.objects.create(
            name="Original issuer", pan="999", created_by=self.admin
        )
        preview = self.post(f"{BILLS}/preview", self.draft, 200)
        assert preview == {
            "firmSubtotal": 210.50,
            "govtSubtotal": 20,
            "standingDiscount": 0,
            "extraDiscount": 0.45,
            "taxableAmount": 210.05,
            "taxAmount": 27.31,
            "total": 257.36,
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
        assert paid["paidAmount"] == 20 and paid["balance"] == 237.36
        assert self.post(url + "/payments", self.payment, 200)["payments"] == paid["payments"]
        self.post(url + "/payments", {**self.payment, "amount": 10}, 409)
        self.post(url + "/void", {"reason": "Duplicate"}, 409)
        self.post(
            url + "/payments", {**self.payment, "requestKey": str(uuid4()), "amount": 237.36}, 200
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
        assert totals["collected"] == totals["billed"] == 257.36
        assert totals["unpaidCount"] == totals["overdueAmount"] == totals["outstanding"] == 0

    def test_fixed_engagement_issues_one_bill_and_replays_safely(self):
        self.service.fee_type = "FIXED"
        self.service.firm_fee = Decimal("1500")
        self.service.save()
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
        assert bill.total == Decimal("1500.00")
        assert self.client.get(f"{BILLS}/{bill.pk}").json()["engagementId"] == created["id"]

    def test_engagement_draft_is_priceable_only_by_billing_staff(self):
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
        assert bill["items"][0]["firmFee"] is None and bill["items"][0]["govtFee"] == 0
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
        self.service.fee_type, self.service.firm_fee = "FIXED", Decimal("300")
        self.service.save()
        created = self.post(
            ENGAGEMENTS,
            {"companyId": self.company.pk, "serviceId": self.service.pk, "agreedFee": "250"},
            201,
        )
        bill = Bill.objects.get(engagement_id=created["id"])
        assert bill.is_draft
        line = bill.items.get()
        assert line.firm_fee == Decimal("250") and line.govt_fee == 0
        self.service.status = "ARCHIVED"
        self.service.save()
        self.post(f"{BILLS}/{bill.pk}/issue", {"firmFee": "250", "govtFee": "23"}, 200)
        assert self.client.get(BILLS + "/summary").json()["billed"] == 273

    def test_retired_rules_are_ignored_and_issued_bill_snapshots_survive(self):
        apps = (
            MigrationLoader(connection)
            .project_state([("billing", "0003_engagement_bills_and_drafts")])
            .apps
        )
        apps.get_model("billing", "CompanyDiscount").objects.create(
            company_id=self.company.pk, created_by_id=self.admin.pk, type="PERCENTAGE", value=100
        )
        assert self.client.get(DISCOUNTS).status_code == 404
        assert self.client.get(f"{DISCOUNTS}/{self.company.pk}").status_code == 404
        assert (
            self.client.put(f"{DISCOUNTS}/{self.company.pk}", {}, format="json").status_code == 404
        )
        assert self.client.get(f"{BILLS}/options/categories").status_code == 404
        assert not Permission.objects.filter(codename="manage_company_discount").exists()

        # Simulate an already-issued invoice from before retirement, including its recorded tax.
        bill = self.post(BILLS, self.draft, 201)
        stored = Bill.objects.get(pk=bill["id"])
        stored.standing_discount_type = "FIXED"
        stored.standing_discount_value = stored.standing_discount = Decimal("50")
        stored.taxable_amount, stored.tax_amount = Decimal("160.05"), Decimal("20.81")
        stored.total = Decimal("200.86")
        stored.save()
        replay = self.post(BILLS, self.draft, 200)
        assert replay["amounts"]["standingDiscount"] == 50
        assert replay["balance"] == 200.86

        preview = self.post(f"{BILLS}/preview", self.draft, 200)
        assert preview["standingDiscount"] == 0 and preview["total"] == 257.36
        created = self.post(
            ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": self.service.pk}, 201
        )
        draft = Bill.objects.get(engagement_id=created["id"])
        # An outstanding draft may also have a standing discount snapshot from before retirement.
        draft.standing_discount_type = "FIXED"
        draft.standing_discount_value = draft.standing_discount = Decimal("50")
        draft.save()
        issued = self.post(f"{BILLS}/{draft.pk}/issue", {"firmFee": 150, "govtFee": 20}, 200)
        assert issued["amounts"]["standingDiscount"] == 0 and issued["balance"] == 170
        assert issued["standingDiscountType"] == "" and issued["standingDiscountValue"] == 0

    def test_zero_fee_engagement_does_not_create_receivables(self):
        self.service.fee_type, self.service.firm_fee = "FIXED", Decimal("0")
        self.service.save()
        created = self.post(
            ENGAGEMENTS, {"companyId": self.company.pk, "serviceId": self.service.pk}, 201
        )
        bill = self.client.get(BILLS).json()["results"][0]
        assert bill["engagementId"] == created["id"] and bill["status"] == "PAID"
        assert bill["balance"] == 0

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
        assert self.client.get(BILLS + "/summary", {"period": "today"}).status_code == 403

        def grant(code):
            role.permissions.set([Permission.objects.get(codename=code)])

        grant("view_company_bill")
        assert self.client.get(url).status_code == 200
        assert self.client.get(BILLS + "/summary", {"period": "total"}).json()["billCount"] == 1
        self.post(BILLS, self.draft, 403)
        self.post(url + "/payments", self.payment, 403)
        assert self.client.get(BILLS + "/options/companies").status_code == 200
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
            for period in ("today", "week", "month", "year", "total"):
                response = self.client.get(BILLS + "/summary", {"period": period}, HTTP_HOST=host)
                assert response.status_code == 200
                assert set(response.json().values()) == {0}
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
