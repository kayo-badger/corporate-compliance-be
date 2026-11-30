"""Corporate resource access is tenant-wide once its capability is granted.

Relationship ownership is workflow metadata, not a hidden authorization rule.
The schema selected by tenant middleware is the row boundary. Permissions are
checked separately before views and audit trails use this scope.
"""

from django.db import connection
from django_tenants.utils import get_public_schema_name

from src.libs.permissions import is_staff_account


def scope_to_tenant(queryset, user):
    if connection.schema_name == get_public_schema_name() or not is_staff_account(user):
        return queryset.none()
    return queryset
