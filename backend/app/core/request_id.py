"""Request ID (task C5, proposal in README "HTTP plumbing").

An incoming ``X-Request-Id`` is accepted only when it is 1 to 64 letters, digits or hyphens.
Anything else is replaced by a new ID, so a caller cannot put text or line breaks into the logs.
The ID goes back on every response, errors included, and is available to logging and audit
through ``get_request_id()``. It is also kept in ``scope["state"]``, so ``request.state.request_id``
works, including for a response made after the context variable has been reset.
"""

import re
import uuid
from contextvars import ContextVar

from starlette.datastructures import MutableHeaders
from starlette.types import ASGIApp, Message, Receive, Scope, Send

REQUEST_ID_HEADER = "X-Request-Id"

_VALID_ID = re.compile(r"[A-Za-z0-9-]{1,64}")
_request_id: ContextVar[str | None] = ContextVar("request_id", default=None)


def get_request_id() -> str | None:
    """The ID of the request being handled, or None outside a request."""
    return _request_id.get()


def new_request_id() -> str:
    return str(uuid.uuid4())


def accept_or_create(incoming: str | None) -> str:
    """The incoming ID when it is safe, otherwise a new one."""
    if incoming is not None and _VALID_ID.fullmatch(incoming):
        return incoming
    return new_request_id()


class RequestIdMiddleware:
    """Pure ASGI middleware. Add it last, so it is the outermost one."""

    def __init__(self, app: ASGIApp) -> None:
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        incoming: str | None = None
        for name, value in scope["headers"]:
            if name == b"x-request-id":
                incoming = value.decode("latin-1")
                break
        request_id = accept_or_create(incoming)
        scope.setdefault("state", {})["request_id"] = request_id

        async def send_with_id(message: Message) -> None:
            if message["type"] == "http.response.start":
                MutableHeaders(scope=message)[REQUEST_ID_HEADER] = request_id
            await send(message)

        token = _request_id.set(request_id)
        try:
            await self.app(scope, receive, send_with_id)
        finally:
            _request_id.reset(token)
