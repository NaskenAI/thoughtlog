"""Errors as RFC 9457 problem details (task C5, proposal in README "HTTP plumbing").

One registry maps each stable machine code to its HTTP status and title. Handlers raise
``ApiError("entry.not_found")``. A response has the fields ``type``, ``title``, ``status``,
``code`` and ``request_id``, and never any patient content: no detail text, no echoed input.

Install, in this order (the last one added is the outermost):
``install_error_handlers(app)``, then ``app.add_middleware(UnhandledErrorMiddleware)``,
``app.add_middleware(RequestLogMiddleware)`` and ``app.add_middleware(RequestIdMiddleware)``.
The app factory (task D6) does this in one place.
"""

import re
from collections.abc import Mapping
from dataclasses import dataclass
from types import MappingProxyType
from typing import Any

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException as StarletteHTTPException
from starlette.types import ASGIApp, Message, Receive, Scope, Send

from app.core.request_id import REQUEST_ID_HEADER, get_request_id

PROBLEM_MEDIA_TYPE = "application/problem+json"
TYPE_PREFIX = "urn:thoughtlog:error:"
MAX_VALIDATION_ERRORS = 20


@dataclass(frozen=True)
class ErrorSpec:
    status: int
    title: str


# The one registry. Spec section 13 names entry.not_found, packet.range_too_large and
# share.hash_mismatch; the HTTP statuses and titles are proposed and Sumukha confirms them.
# Every title is fixed text: it never holds anything from the request.
ERROR_REGISTRY: Mapping[str, ErrorSpec] = MappingProxyType(
    {
        "entry.not_found": ErrorSpec(404, "The entry was not found"),
        "packet.range_too_large": ErrorSpec(422, "The date range is too large"),
        "share.hash_mismatch": ErrorSpec(409, "The summary changed since it was reviewed"),
        "idempotency.key_reused": ErrorSpec(422, "The idempotency key was used for a different request"),
        "auth.token_rejected": ErrorSpec(401, "The sign-in token was not accepted"),
        "auth.user_unknown": ErrorSpec(403, "This user is not known to ThoughtLog"),
        "auth.forbidden": ErrorSpec(403, "This is not allowed"),
        # The identity provider's keys cannot be fetched, so the token cannot be checked.
        "auth.keys_unavailable": ErrorSpec(503, "Sign-in cannot be checked right now"),
        "request.invalid": ErrorSpec(422, "The request is not valid"),
        "request.rejected": ErrorSpec(400, "The request was rejected"),
        "route.not_found": ErrorSpec(404, "There is nothing at this address"),
        "route.method_not_allowed": ErrorSpec(405, "This method is not allowed here"),
        "server.error": ErrorSpec(500, "Something went wrong"),
    }
)


class ApiError(Exception):
    """Raised by handlers. Carries only a registered code, never a message with content."""

    def __init__(self, code: str) -> None:
        if code not in ERROR_REGISTRY:
            raise KeyError(f"{code!r} is not in the error registry")
        super().__init__(code)
        self.code = code


def request_id_of(request: Request) -> str | None:
    state_id = request.scope.get("state", {}).get("request_id")
    return state_id if isinstance(state_id, str) else get_request_id()


def problem_body(code: str, request_id: str | None, status: int | None = None) -> dict[str, Any]:
    spec = ERROR_REGISTRY[code]
    return {
        "type": f"{TYPE_PREFIX}{code}",
        "title": spec.title,
        "status": status if status is not None else spec.status,
        "code": code,
        "request_id": request_id,
    }


def problem_response(
    code: str,
    request_id: str | None,
    status: int | None = None,
    extra: Mapping[str, Any] | None = None,
) -> JSONResponse:
    body = problem_body(code, request_id, status)
    if extra:
        body.update(extra)
    headers = {REQUEST_ID_HEADER: request_id} if request_id else None
    return JSONResponse(
        body,
        status_code=body["status"],
        media_type=PROBLEM_MEDIA_TYPE,
        headers=headers,
    )


_FIELD_NAME = re.compile(r"[A-Za-z_][A-Za-z0-9_]{0,63}")


def _safe_location(loc: tuple[Any, ...], error_type: str) -> list[str | int]:
    """The field path of a validation error, without anything the caller typed.

    A name that is not a plain identifier, and the key of an unexpected field, could be text
    the caller chose, so they become ``*``.
    """
    safe: list[str | int] = []
    for index, part in enumerate(loc):
        is_last = index == len(loc) - 1
        if isinstance(part, int):
            safe.append(part)
        elif isinstance(part, str) and _FIELD_NAME.fullmatch(part):
            safe.append("*" if (is_last and error_type == "extra_forbidden") else part)
        else:
            safe.append("*")
    return safe


async def _handle_api_error(request: Request, exc: Exception) -> JSONResponse:
    assert isinstance(exc, ApiError)
    return problem_response(exc.code, request_id_of(request))


async def _handle_validation_error(request: Request, exc: Exception) -> JSONResponse:
    assert isinstance(exc, RequestValidationError)
    # FastAPI's own response echoes the submitted value, which could be entry text. Keep the
    # path and the error type only.
    errors = [
        {"loc": _safe_location(tuple(error["loc"]), str(error["type"])), "type": str(error["type"])}
        for error in exc.errors()[:MAX_VALIDATION_ERRORS]
    ]
    return problem_response("request.invalid", request_id_of(request), extra={"errors": errors})


async def _handle_http_exception(request: Request, exc: Exception) -> JSONResponse:
    assert isinstance(exc, StarletteHTTPException)
    request_id = request_id_of(request)
    if exc.status_code == 404:
        return problem_response("route.not_found", request_id)
    if exc.status_code == 405:
        response = problem_response("route.method_not_allowed", request_id)
        allow = (exc.headers or {}).get("Allow")
        if allow:
            response.headers["Allow"] = allow
        return response
    if exc.status_code >= 500:
        return problem_response("server.error", request_id, status=exc.status_code)
    return problem_response("request.rejected", request_id, status=exc.status_code)


def install_error_handlers(app: FastAPI) -> None:
    """Problem details for ApiError, validation errors and framework errors (404, 405)."""
    app.add_exception_handler(ApiError, _handle_api_error)
    app.add_exception_handler(RequestValidationError, _handle_validation_error)
    app.add_exception_handler(StarletteHTTPException, _handle_http_exception)


class UnhandledErrorMiddleware:
    """Turns any other exception into a 500 problem with the code ``server.error``.

    The caller sees no detail. The exception's class name goes to ``scope["state"]`` for the
    request log; its message and traceback go nowhere, because a message can hold entry text.
    The exception is not raised again, so the server does not print it either.
    """

    def __init__(self, app: ASGIApp) -> None:
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        started = False

        async def tracking_send(message: Message) -> None:
            nonlocal started
            if message["type"] == "http.response.start":
                started = True
            await send(message)

        try:
            await self.app(scope, receive, tracking_send)
        except Exception as exc:  # noqa: BLE001 - every unexpected error becomes a 500 problem
            state = scope.setdefault("state", {})
            state["error_class"] = type(exc).__name__
            if started:
                return  # Too late for a problem response; the connection ends.
            response = problem_response("server.error", state.get("request_id"))
            await response(scope, receive, send)
