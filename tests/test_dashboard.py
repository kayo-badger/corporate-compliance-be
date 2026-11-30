from tests.base import INTERNAL, TenantAPITestCase


class DashboardTests(TenantAPITestCase):
    url = f"{INTERNAL}/core/dashboard-summary"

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
