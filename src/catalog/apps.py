from django.apps import AppConfig


class CatalogConfig(AppConfig):
    name = "src.catalog"
    verbose_name = "Service Catalogue"

    def ready(self):
        from . import signals  # noqa: F401
