from src.base.constants import BaseEnum


class Genders(BaseEnum):
    MALE = "MALE"
    FEMALE = "FEMALE"
    OTHER = "OTHER"
    RATHER_NOT_TO_SAY = "RATHER_NOT_TO_SAY"


SYSTEM_USER_ROLE = "SYSTEM-USER"
STUDENT_ROLE = "STUDENT"
WORKSPACE_ADMIN_ROLE = "WORKSPACE-ADMIN"

# Account administration is reserved to workspace administrators. view_user
# remains grantable for the read-only staff directory used by assignment pickers.
ADMIN_ONLY_PERMISSIONS = frozenset(
    {
        "add_user",
        "edit_user",
        "delete_user",
        "view_user_role",
        "add_user_role",
        "edit_user_role",
        "delete_user_role",
    }
)

# Roles the system attaches itself; never offered in a role picker.
INTERNAL_ROLES = (SYSTEM_USER_ROLE, STUDENT_ROLE, WORKSPACE_ADMIN_ROLE)


class VerificationTypes(BaseEnum):
    OTP = "OTP"
    LINK = "LINK"
