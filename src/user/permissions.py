from typing import ClassVar

from rest_framework.permissions import BasePermission

from src.libs.permissions import ModelPermission, is_staff_account, is_workspace_admin


class WorkspaceAdminPermission(BasePermission):
    def has_permission(self, request, view):
        return is_staff_account(request.user) and is_workspace_admin(request.user)


class StaffDirectoryPermission(ModelPermission):
    permission_map: ClassVar[dict[str, object]] = {"SAFE_METHODS": "view_user"}
