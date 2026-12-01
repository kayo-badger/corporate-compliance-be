"""Corporate audit resources; scopes match the business APIs' tenant boundary."""

from collections.abc import Callable
from dataclasses import dataclass
from typing import Any

from django.db.models import QuerySet

from src.billing.models import Bill, BillLine, CompanyDiscount, Payment
from src.catalog.models import Service, ServiceCategory
from src.communications.models import Enquiry, Interaction
from src.core.models import OrganizationDetails
from src.crm.models import (
    Client,
    Company,
    CompanyCategory,
    CompanyLicence,
    CompanyLocation,
    CompanyNote,
    CompanyStakeholder,
)
from src.engagements.models import Engagement
from src.libs.scoping import scope_to_tenant


@dataclass(frozen=True)
class AuditResource:
    slug: str
    model: Any
    label: str
    permission: str
    scope: Callable[[QuerySet, object], QuerySet]
    describe: Callable[[Any], str]
    related: tuple[str, ...] = ()


RESOURCES = (
    AuditResource(
        "bill", Bill, "Bills", "view_company_bill", scope_to_tenant, lambda bill: bill.bill_number
    ),
    AuditResource(
        "bill-line",
        BillLine,
        "Bill lines",
        "view_company_bill",
        scope_to_tenant,
        lambda line: line.description,
    ),
    AuditResource(
        "bill-payment", Payment, "Bill payments", "view_company_bill", scope_to_tenant, str
    ),
    AuditResource(
        "company-discount",
        CompanyDiscount,
        "Company discounts",
        "manage_company_discount",
        scope_to_tenant,
        str,
    ),
    AuditResource(
        "organization-details",
        OrganizationDetails,
        "Organization details",
        "view_organization_details",
        scope_to_tenant,
        str,
    ),
    AuditResource("client", Client, "Clients", "view_client", scope_to_tenant, str),
    AuditResource("company", Company, "Companies", "view_company", scope_to_tenant, str),
    AuditResource(
        "company-category",
        CompanyCategory,
        "Company categories",
        "view_company_category",
        scope_to_tenant,
        str,
    ),
    AuditResource(
        "company-location",
        CompanyLocation,
        "Company locations",
        "view_company_location",
        scope_to_tenant,
        str,
    ),
    AuditResource(
        "company-licence",
        CompanyLicence,
        "Company licences",
        "view_company_licence",
        scope_to_tenant,
        str,
    ),
    AuditResource(
        "company-stakeholder",
        CompanyStakeholder,
        "Company stakeholders",
        "view_company_stakeholder",
        scope_to_tenant,
        str,
    ),
    AuditResource(
        "company-note", CompanyNote, "Company notes", "view_company_note", scope_to_tenant, str
    ),
    AuditResource(
        "service-category",
        ServiceCategory,
        "Service categories",
        "view_service_category",
        scope_to_tenant,
        str,
    ),
    AuditResource("service", Service, "Services", "view_service", scope_to_tenant, str),
    AuditResource(
        "engagement", Engagement, "Engagements", "view_company_service", scope_to_tenant, str
    ),
    AuditResource("enquiry", Enquiry, "Enquiries", "view_enquiry_log", scope_to_tenant, str),
    AuditResource(
        "interaction", Interaction, "Interactions", "view_log_interaction", scope_to_tenant, str
    ),
)
BY_SLUG = {resource.slug: resource for resource in RESOURCES}


def readable_resources(permissions: set[str]) -> list[AuditResource]:
    return [resource for resource in RESOURCES if resource.permission in permissions]
