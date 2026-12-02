from src.catalog.models import Service
from tests.base import INTERNAL, TenantAPITestCase


class DashboardTests(TenantAPITestCase):
    url = f"{INTERNAL}/core/dashboard-summary"

    def test_service_counts_distinguish_active_and_archived_catalogue_entries(self):
        self.authenticate_as_admin()
        baseline = self.client.get(self.url).json()
        Service.objects.create(name="New active service", created_by=self.admin)
        Service.objects.create(name="Retired service", status="ARCHIVED", created_by=self.admin)
        Service.objects.create(name="Deleted service", is_archived=True, created_by=self.admin)
        updated = self.client.get(self.url).json()
        self.assertEqual(updated["activeServices"], baseline["activeServices"] + 1)
        self.assertEqual(updated["totalServices"], baseline["totalServices"] + 2)

    def test_summary_only_counts_resources_the_account_can_list(self):
        self.make_user("reader", "STAFF")
        self.authenticate("reader")
        self.assertEqual(self.client.get(self.url).json(), {"totalClients": 0, "totalCompanies": 0})
        self.authenticate_as_admin()
        summary = self.client.get(self.url).json()
        self.assertEqual(summary["totalUsers"], 2)
        self.assertEqual(
            summary["totalEngagementsSection"],
            {"pending": 0, "inProgress": 0, "completed": 0, "cancelled": 0},
        )
