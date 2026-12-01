"""Plain-module tests. These need no database."""

from fastapi import FastAPI

from app.main import app


def test_app_is_a_fastapi_application() -> None:
    assert isinstance(app, FastAPI)
