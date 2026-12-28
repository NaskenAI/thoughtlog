"""Structured JSON logging without content (task C5, proposal in README "HTTP plumbing").

One JSON line per request with fields from an allow-list: request ID, method, route template,
status, duration and user ID. ``log_event`` rejects any other field, so text cannot slip in by
accident. Request and response bodies, query parameters and SQL parameters are never logged. For
an exception only its class name is logged, never its message or traceback.
"""

import json
import logging
import time
from datetime import UTC, datetime
from typing import Any

from starlette.types import ASGIApp, Message, Receive, Scope, Send

from app.core.request_id import get_request_id

LOGGER_NAME = "thoughtlog"
ALLOWED_FIELDS = frozenset(
    {"request_id", "method", "route", "status", "duration_ms", "user_id", "error_class"}
)
_MAX_TEXT = 200
_logger = logging.getLogger(LOGGER_NAME)


def log_event(event: str, **fields: Any) -> None:
    """Writes one log line. Only fields on the allow-list are accepted."""
    unknown = set(fields) - ALLOWED_FIELDS
    if unknown:
        raise ValueError(f"fields not allowed in a log line: {sorted(unknown)}")
    _logger.info(event, extra={"log_fields": fields})


class JsonFormatter(logging.Formatter):
    """One JSON object per line. It never prints exception text or tracebacks."""

    def format(self, record: logging.LogRecord) -> str:
        line: dict[str, Any] = {
            "time": datetime.fromtimestamp(record.created, UTC).isoformat(timespec="milliseconds"),
            "level": record.levelname.lower(),
            "event": record.getMessage(),
        }
        fields: dict[str, Any] = dict(getattr(record, "log_fields", {}))
        fields.setdefault("request_id", get_request_id())
        for name, value in fields.items():
            if name in ALLOWED_FIELDS and value is not None:
                line[name] = value[:_MAX_TEXT] if isinstance(value, str) else value
        return json.dumps(line, ensure_ascii=False)


def configure_logging(level: int = logging.INFO) -> None:
    """Sends the application's log lines to standard output as JSON.

    It also switches off the server's own access log, because that prints the full path and
    the query string, which can hold text.
    """
    handler = logging.StreamHandler()
    handler.setFormatter(JsonFormatter())
    _logger.handlers[:] = [handler]
    _logger.setLevel(level)
    _logger.propagate = False
    logging.getLogger("uvicorn.access").disabled = True


class RequestLogMiddleware:
    """Pure ASGI middleware: logs one line when each request ends.

    Add it between ``UnhandledErrorMiddleware`` (inside) and ``RequestIdMiddleware`` (outside).
    The route is the template, such as ``/v1/entries/{entry_id}``, never the real path.
    """

    def __init__(self, app: ASGIApp) -> None:
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        started = time.perf_counter()
        status = 0

        async def recording_send(message: Message) -> None:
            nonlocal status
            if message["type"] == "http.response.start":
                status = int(message["status"])
            await send(message)

        try:
            await self.app(scope, receive, recording_send)
        finally:
            state = scope.get("state", {})
            route = scope.get("route")
            fields: dict[str, Any] = {
                "request_id": state.get("request_id"),
                "method": scope["method"],
                "route": getattr(route, "path", None) or "unmatched",
                "status": status,
                "duration_ms": round((time.perf_counter() - started) * 1000, 1),
                "user_id": state.get("user_id"),
                "error_class": state.get("error_class"),
            }
            log_event("request", **{k: v for k, v in fields.items() if v is not None})
