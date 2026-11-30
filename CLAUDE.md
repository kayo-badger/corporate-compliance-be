# BCMS Backend Instructions

[AGENTS.md](AGENTS.md) is the engineering guide for this Django repository.
Read it before changing models, serializers, permissions, querysets, migrations,
fixtures or tests.

Preserve tenant isolation, resource capabilities, model/database invariants,
soft archives, audit actors and attributed history. Keep business logic in the
appropriate corporate app and tenant provisioning in tenant lifecycle helpers.
Default catalogue loading must preserve tenant edits and remain safe to retry.
Run the documented migration, Django, Ruff and PostgreSQL regression checks.
Frontend guidance belongs in the frontend repository.
