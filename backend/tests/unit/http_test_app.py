"""A small app for the HTTP plumbing tests: the three modules, installed in the order the
README describes. The real app factory (task D6) does the same in one place."""

from fastapi import FastAPI, HTTPException, Request
from pydantic import BaseModel, ConfigDict, Field

from app.core.errors import (
    ApiError,
    UnhandledErrorMiddleware,
    install_error_handlers,
)
from app.core.logging import RequestLogMiddleware
from app.core.request_id import RequestIdMiddleware, get_request_id


class NoteIn(BaseModel):
    model_config = ConfigDict(extra="forbid")
    text: str = Field(max_length=40)
    mood: int | None = None


def build_app() -> FastAPI:
    app = FastAPI()
    install_error_handlers(app)
    app.add_middleware(UnhandledErrorMiddleware)
    app.add_middleware(RequestLogMiddleware)
    app.add_middleware(RequestIdMiddleware)

    @app.get("/ok")
    def ok() -> dict[str, str | None]:
        return {"request_id_seen_by_handler": get_request_id()}

    @app.get("/entries/{entry_id}")
    def entry(entry_id: str, request: Request) -> None:
        request.state.user_id = "11111111-1111-1111-1111-111111111111"
        raise ApiError("entry.not_found")

    @app.post("/notes")
    def create_note(note: NoteIn) -> dict[str, bool]:
        return {"saved": True}

    @app.get("/boom")
    def boom(q: str) -> None:
        # The message holds the caller's text on purpose, as a careless handler might do.
        raise RuntimeError(f"could not save: {q}")

    @app.get("/teapot")
    def teapot() -> None:
        raise HTTPException(status_code=418, detail="detail text that must not be echoed")

    return app
