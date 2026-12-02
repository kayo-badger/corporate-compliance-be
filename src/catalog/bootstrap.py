"""Load portable Django fixtures with tenant-local relations and audit actors."""

from dataclasses import dataclass
from pathlib import Path

from django.core import serializers
from django.db import connection, transaction
from django_tenants.utils import get_public_schema_name

from src.crm.models import CompanyCategory
from src.user.models import User
from tenants.models import Tenant

from .models import Service, ServiceCategory

FIXTURES = Path(__file__).parent / "fixtures"


@dataclass
class CatalogSeedResult:
    company_categories_created: int = 0
    categories_created: int = 0
    services_created: int = 0
    records_adopted: int = 0
    services_skipped: int = 0


def _fixture(filename, expected_model):
    objects = [
        row.object for row in serializers.deserialize("json", (FIXTURES / filename).read_text())
    ]
    if any(type(row) is not expected_model or not row.seed_key for row in objects):
        raise ValueError(f"Invalid catalogue fixture: {filename}")
    return objects


def _existing(template, actor, result):
    model = type(template)
    record = model.objects.select_for_update().filter(seed_key=template.seed_key).first()
    if record is not None:
        return record
    # Adopt pre-existing matching names without replacing tenant-specific values.
    # Include archived rows so loading defaults never revives a removed service.
    record = (
        model.objects.select_for_update()
        .filter(name__iexact=template.name)
        .order_by("is_archived", "id")
        .first()
    )
    if record is not None:
        if record.seed_key is not None:
            raise ValueError(f"Conflicting catalogue seed identity: {template.seed_key}")
        record.seed_key = template.seed_key
        record.updated_by = actor
        record.save(update_fields=["seed_key", "updated_by", "updated_at"])
        result.records_adopted += 1
    return record


@transaction.atomic
def seed_default_catalog(*, actor=None):
    """Fill missing defaults; preserve edited, renamed, moved and archived rows.

    Return None until an audit actor exists. No public-schema catalogue is ever
    created. The tenant lock serializes retries and concurrent provisioning.
    """
    if connection.schema_name == get_public_schema_name():
        raise ValueError("Default services must be loaded inside a tenant schema.")
    Tenant.objects.select_for_update().get(schema_name=connection.schema_name)
    users = User.objects.filter(is_archived=False)
    actor = (
        users.get(pk=actor.pk)
        if actor is not None
        else users.order_by("-is_active", "-is_superuser", "id").first()
    )
    if actor is None:
        return None

    result = CatalogSeedResult()
    company_fixture = FIXTURES.parents[1] / "crm" / "fixtures" / "company_categories_v1.json"
    for template in _fixture(company_fixture, CompanyCategory):
        if _existing(template, actor, result) is None:
            template.created_by = actor
            template.save(force_insert=True)
            result.company_categories_created += 1
    categories = {}
    for template in _fixture("default_service_categories.json", ServiceCategory):
        fixture_id = template.pk
        category = _existing(template, actor, result)
        if category is None:
            template.pk = None
            template.created_by = actor
            template.save(force_insert=True)
            category = template
            result.categories_created += 1
        categories[fixture_id] = category

    for template in _fixture("default_services.json", Service):
        if _existing(template, actor, result) is not None:
            continue
        category = categories[template.category_id] if template.category_id is not None else None
        if category is not None and category.is_archived:
            result.services_skipped += 1
            continue
        template.pk = None
        template.category = category
        template.created_by = actor
        template.save(force_insert=True)
        result.services_created += 1
    return result
