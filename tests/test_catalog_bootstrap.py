"""Portable default fixtures and the real tenant/account provisioning lifecycle."""

from decimal import Decimal
from io import StringIO
from types import SimpleNamespace
from unittest.mock import patch

from django.core.exceptions import ValidationError
from django.core.management import call_command, get_commands
from django.core.management.base import CommandError
from django.db import connection
from django.test import override_settings
from django_tenants.models import TenantMixin
from django_tenants.signals import post_schema_sync
from django_tenants.test.cases import TenantTestCase
from django_tenants.utils import schema_context

from control_plane.serializers import TenantCreateSerializer, TenantUserCreateSerializer
from src.catalog.bootstrap import _fixture, seed_default_catalog
from src.catalog.models import Service, ServiceCategory
from src.crm.models import CompanyCategory
from src.user.models import User


class CatalogBootstrapTests(TenantTestCase):
    def setUp(self):
        self.enterContext(override_settings(CATALOG_AUTO_SEED=True))
        super().setUp()

    @staticmethod
    def get_test_schema_name():
        return "test_catalog_bootstrap"

    @staticmethod
    def get_test_tenant_domain():
        return "catalog-bootstrap.test.localhost"

    @classmethod
    def setup_tenant(cls, tenant):
        tenant.name = "Catalogue Bootstrap QA"
        tenant.subdomain = "catalog-bootstrap"
        return tenant

    def create_actor(self, **overrides):
        return User.objects.create_superuser(
            username="catalog-admin",
            email="catalog-admin@example.test",
            password="CatalogPass!234",
            **overrides,
        )

    def assert_seed_counts(self):
        assert CompanyCategory.objects.count() == 10
        assert ServiceCategory.objects.count() == 10
        assert Service.objects.count() == 44

    def test_company_category_reseed_preserves_renames_and_deletions(self):
        actor = self.create_actor()
        category = CompanyCategory.objects.get(seed_key="it")
        category.name = "Software"
        category.updated_by = actor
        category.save()
        category.is_archived = True
        category.save()
        result = seed_default_catalog(actor=actor)
        assert result.company_categories_created == 0
        self.assert_seed_counts()
        category.refresh_from_db()
        assert category.is_archived and category.name == "Software"

    def test_new_schema_waits_for_an_audit_actor_then_first_account_loads_fixtures(self):
        assert User.objects.count() == 0
        assert Service.objects.count() == 0
        assert seed_default_catalog() is None
        post_schema_sync.send(sender=TenantMixin, tenant=self.tenant)
        assert Service.objects.count() == 0
        actor = self.create_actor(id=73001)
        self.assert_seed_counts()
        assert set(Service.objects.values_list("created_by_id", flat=True)) == {actor.pk}
        assert set(ServiceCategory.objects.values_list("created_by_id", flat=True)) == {actor.pk}
        assert Service.history.count() == 44
        assert Service.history.first().history_user_id == actor.pk
        for record in [*ServiceCategory.objects.all(), *Service.objects.all()]:
            record.full_clean()

    def test_import_preserves_chosen_fee_unicode_options_and_zero_government_fees(self):
        self.create_actor()
        company = Service.objects.get(name__iexact="Company registration")
        assert company.firm_fee == Decimal("15000.00")
        assert company.category.name == "Incorporation & Registration (कम्पनी स्थापना तथा दर्ता)"
        assert company.govt_fee_type == "VARIES"
        assert company.govt_fee is None
        assert company.typical_duration_min == 15
        assert company.typical_duration_max == 25
        assert Service.objects.filter(name__iexact="Company registration").count() == 1
        pan = Service.objects.get(name="PAN Registration")
        assert pan.govt_fee_type == "FIXED"
        assert pan.govt_fee == Decimal("0.00")
        assert Service.objects.get(name="Tax Dispute Representation").fee_type == "HOURLY"
        assert Service.objects.get(name="Tax Dispute Representation").firm_fee is None
        assert Service.objects.get(name="Wada Registration").description == ""
        assert Service.objects.get(name="VAT Return Filing").billing_frequency == "MONTHLY"

    def test_seeding_a_service_without_a_category(self):
        with override_settings(CATALOG_AUTO_SEED=False):
            actor = self.create_actor()

        def fixture(filename, model):
            rows = _fixture(filename, model)
            if model is Service:
                rows[0].category = None
            return rows

        with patch("src.catalog.bootstrap._fixture", side_effect=fixture):
            result = seed_default_catalog(actor=actor)
        assert result.services_created == 44
        assert Service.objects.filter(category__isnull=True).count() == 1

    def test_fixture_ids_are_remapped_to_actual_tenant_category_ids(self):
        with override_settings(CATALOG_AUTO_SEED=False):
            actor = self.create_actor()
        local = ServiceCategory.objects.create(name="Local category", created_by=actor)
        result = seed_default_catalog(actor=actor)
        assert result.categories_created == 10
        assert result.services_created == 44
        company = Service.objects.get(seed_key="company-registration")
        assert company.category_id > local.pk
        assert company.category.seed_key == "incorporation-registration"

    def test_retries_preserve_renames_fees_order_category_edits_and_archives(self):
        actor = self.create_actor()
        company = Service.objects.get(seed_key="company-registration")
        company.name = "Our incorporation package"
        company.firm_fee = Decimal("17500.00")
        company.sort_order = 800
        company.save()
        company.category.name = "Our registration services"
        company.category.save()
        retired = Service.objects.get(seed_key="name-reservation")
        retired.is_archived = True
        retired.save()
        paused = Service.objects.get(seed_key="statutory-audit")
        paused.status = "ARCHIVED"
        paused.save()
        history_count = Service.history.count()
        for _ in range(2):
            result = seed_default_catalog(actor=actor)
            assert (
                result.categories_created == result.services_created == result.records_adopted == 0
            )
        self.assert_seed_counts()
        company.refresh_from_db()
        assert company.name == "Our Incorporation Package"
        assert company.firm_fee == Decimal("17500.00")
        assert company.sort_order == 800
        assert company.category.name == "Our Registration Services"
        assert Service.objects.get(pk=retired.pk).is_archived
        assert Service.objects.get(pk=paused.pk).status == "ARCHIVED"
        assert Service.history.count() == history_count

    def test_existing_names_are_adopted_without_overwriting_values(self):
        with override_settings(CATALOG_AUTO_SEED=False):
            actor = self.create_actor()
        category = ServiceCategory.objects.create(
            name="Incorporation & Registration (कम्पनी स्थापना तथा दर्ता)",
            description="Our category description",
            created_by=actor,
        )
        company = Service.objects.create(
            name="COMPANY REGISTRATION",
            category=category,
            fee_type="FIXED",
            firm_fee=Decimal("999.00"),
            description="Negotiated",
            created_by=actor,
        )
        result = seed_default_catalog(actor=actor)
        assert result.categories_created == 9
        assert result.services_created == 43
        assert result.records_adopted == 2
        company.refresh_from_db()
        assert company.seed_key == "company-registration"
        assert company.firm_fee == Decimal("999.00")
        assert company.description == "Negotiated"
        assert company.created_by_id == actor.pk
        assert category.description == "Our category description"
        self.assert_seed_counts()

    def test_archived_category_does_not_receive_new_live_defaults(self):
        with override_settings(CATALOG_AUTO_SEED=False):
            actor = self.create_actor()
        category = ServiceCategory.objects.create(
            name="Incorporation & Registration (कम्पनी स्थापना तथा दर्ता)",
            is_archived=True,
            created_by=actor,
        )
        result = seed_default_catalog(actor=actor)
        assert result.services_skipped == 8
        assert not Service.objects.filter(category=category).exists()
        assert Service.objects.count() == 36
        category.refresh_from_db()
        assert category.is_archived

    def test_invalid_fixture_rolls_back_categories_services_and_history(self):
        with override_settings(CATALOG_AUTO_SEED=False):
            actor = self.create_actor()

        def invalid_fixture(filename, model):
            rows = _fixture(filename, model)
            if model is Service:
                rows[-1].firm_fee = Decimal("-1")
            return rows

        with (
            patch("src.catalog.bootstrap._fixture", side_effect=invalid_fixture),
            self.assertRaises(ValidationError),
        ):
            seed_default_catalog(actor=actor)
        assert ServiceCategory.objects.count() == Service.objects.count() == 0
        assert ServiceCategory.history.count() == Service.history.count() == 0
        seed_default_catalog(actor=actor)
        self.assert_seed_counts()

    def test_failed_automatic_seed_rolls_back_first_account_and_can_retry(self):
        with (
            patch("src.catalog.bootstrap._fixture", side_effect=ValidationError("Invalid fixture")),
            self.assertRaises(ValidationError),
        ):
            self.create_actor()
        assert (
            User.objects.count() == Service.objects.count() == ServiceCategory.objects.count() == 0
        )
        self.create_actor()
        self.assert_seed_counts()

    def test_additional_users_do_not_reload_or_repair_the_catalogue(self):
        self.create_actor()
        with patch(
            "src.catalog.signals.seed_default_catalog",
            side_effect=AssertionError("Unexpected reload"),
        ):
            User.objects.create_user("second-user", "second@example.test", "AnotherPass!234")
        self.assert_seed_counts()

    def test_schema_ready_hook_can_load_when_an_account_already_exists(self):
        with override_settings(CATALOG_AUTO_SEED=False):
            self.create_actor()
        post_schema_sync.send(sender=TenantMixin, tenant=self.tenant)
        self.assert_seed_counts()
        post_schema_sync.send(sender=TenantMixin, tenant=self.tenant)
        self.assert_seed_counts()

    def test_public_schema_is_skipped_and_manual_command_validates_target(self):
        with patch(
            "src.catalog.signals.seed_default_catalog", side_effect=AssertionError("Public seed")
        ):
            post_schema_sync.send(sender=TenantMixin, tenant=SimpleNamespace(schema_name="public"))
        with schema_context("public"):
            with self.assertRaises(ValueError):
                seed_default_catalog()
            with self.assertRaises(CommandError):
                call_command("seed_catalog", "public", stdout=StringIO())
        with self.assertRaises(CommandError):
            call_command("seed_catalog", self.tenant.schema_name, stdout=StringIO())
        with self.assertRaises(CommandError):
            call_command("seed_catalog", "missing_schema", stdout=StringIO())

    def test_manual_command_can_initialize_and_repeat_without_resetting_fees(self):
        with override_settings(CATALOG_AUTO_SEED=False):
            self.create_actor()
        output = StringIO()
        call_command("seed_catalog", self.tenant.schema_name, stdout=output)
        assert "44 services" in output.getvalue()
        self.assert_seed_counts()
        call_command("seed_catalog", self.tenant.schema_name, stdout=StringIO())
        self.assert_seed_counts()

    def test_register_tenant_command_uses_new_name_and_seeds_existing_workspace(self):
        assert "register_tenant" in get_commands()
        assert "register_college" not in get_commands()
        with override_settings(CATALOG_AUTO_SEED=False):
            self.create_actor()
        connection.set_schema_to_public()
        call_command(
            "register_tenant",
            self.tenant.schema_name,
            self.tenant.name,
            domain=self.tenant.get_primary_domain().domain,
            admin_username="catalog-admin",
            admin_email="catalog-admin@example.test",
            admin_password="CatalogPass!234",
            stdout=StringIO(),
        )
        connection.set_tenant(self.tenant)
        self.assert_seed_counts()

    def test_platform_tenant_and_account_creation_seed_only_the_new_workspace(self):
        actor = self.create_actor()
        local = Service.objects.get(seed_key="company-registration")
        local.firm_fee = Decimal("19000.00")
        local.save()
        connection.set_schema_to_public()
        serializer = TenantCreateSerializer(
            data={"name": "New Fixture Workspace", "subdomain": "catalog-new"}
        )
        assert serializer.is_valid(), serializer.errors
        other = serializer.save()
        try:
            with schema_context(other.schema_name):
                assert Service.objects.count() == User.objects.count() == 0
                user = TenantUserCreateSerializer(
                    data={
                        "username": "new-admin",
                        "email": "new-admin@example.test",
                        "password": "OtherPass!234",
                        "is_superuser": True,
                    }
                )
                assert user.is_valid(), user.errors
                admin = user.save()
                self.assert_seed_counts()
                company = Service.objects.get(seed_key="company-registration")
                assert company.firm_fee == Decimal("15000.00")
                assert company.created_by_id == admin.pk
            with schema_context(self.tenant.schema_name):
                assert Service.objects.get(pk=local.pk).firm_fee == Decimal("19000.00")
                assert Service.objects.get(pk=local.pk).created_by_id == actor.pk
        finally:
            connection.set_schema_to_public()
            with connection.cursor() as cursor:
                cursor.execute("SET CONSTRAINTS ALL IMMEDIATE")
            other.delete(force_drop=True)
            connection.set_tenant(self.tenant)
