"""Gunicorn serves Django; the public HTTPS proxy is the only entry point."""

import os

bind = "0.0.0.0:8000"
workers = int(os.getenv("GUNICORN_WORKERS", "2"))
threads = int(os.getenv("GUNICORN_THREADS", "2"))
worker_class = "gthread"
timeout = int(os.getenv("GUNICORN_TIMEOUT", "60"))
graceful_timeout = 30
accesslog = "-"
errorlog = "-"
capture_output = True
# Container lifecycle uses signals; Gunicorn 27's default control socket would
# try to create ~/.gunicorn in the non-root, read-only production filesystem.
control_socket_disable = True
# Django handles the trusted proxy headers. Gunicorn must not independently
# trust forwarded headers from arbitrary peers.
forwarded_allow_ips = "127.0.0.1,::1"
