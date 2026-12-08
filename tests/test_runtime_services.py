"""Exercise the Redis integrations that unit tests replace with local memory.

Use REDIS_INTEGRATION_TESTS=1 with a disposable Redis instance; CI enables it.
"""

import os
from uuid import uuid4

import pytest
from django.conf import settings
from django.contrib.sessions.backends.cache import SessionStore
from django.core.cache import cache
from django.test import override_settings

from config.celery import app

pytestmark = pytest.mark.skipif(
    os.getenv("REDIS_INTEGRATION_TESTS") != "1",
    reason="Set REDIS_INTEGRATION_TESTS=1 with a disposable Redis instance.",
)


def test_redis_cache_and_sessions():
    redis_cache = {
        "BACKEND": "django_redis.cache.RedisCache",
        "LOCATION": f"redis://{settings.REDIS_HOST}:{settings.REDIS_PORT}/1",
        "OPTIONS": {"CLIENT_CLASS": "django_redis.client.DefaultClient"},
    }
    with override_settings(CACHES={"default": redis_cache}):
        key = f"bcms-runtime-{uuid4().hex}"
        session = SessionStore()
        try:
            assert cache.add(key, 1, timeout=30)
            assert not cache.add(key, 100, timeout=30)
            assert cache.incr(key) == 2
            assert cache.get(key) == 2
            session["runtime_check"] = "ok"
            session.save()
            assert SessionStore(session_key=session.session_key)["runtime_check"] == "ok"
        finally:
            session.delete()
            cache.delete(key)


def test_celery_redis_broker_round_trip():
    queue_name = f"bcms-runtime-{uuid4().hex}"
    with app.connection_for_write() as connection, connection.SimpleQueue(queue_name) as queue:
        try:
            queue.put({"runtime_check": "ok"})
            message = queue.get(block=True, timeout=5)
            assert message.payload == {"runtime_check": "ok"}
            message.ack()
        finally:
            queue.queue.delete()


def test_celery_redis_result_round_trip():
    task_id = str(uuid4())
    try:
        app.backend.store_result(task_id, {"runtime_check": "ok"}, "SUCCESS")
        result = app.AsyncResult(task_id)
        assert result.get(timeout=5) == {"runtime_check": "ok"}
    finally:
        app.backend.forget(task_id)
