from django.apps import AppConfig
from django.db.models.signals import post_migrate


class UserConfig(AppConfig):
    name = "src.user"
    label = "user"

    def ready(self):
        import src.user.default_roles
        import src.user.openapi  # noqa: F401
        from src.user.workspace_admin import refresh_admin_permissions

        post_migrate.connect(
            refresh_admin_permissions, sender=self, dispatch_uid="user.workspace_admin_permissions"
        )
