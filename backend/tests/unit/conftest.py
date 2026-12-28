import logging
from collections.abc import Iterator

import pytest
from fastapi.testclient import TestClient

from app.core.logging import LOGGER_NAME, JsonFormatter
from tests.unit.http_test_app import build_app


class Capture(logging.Handler):
    """Keeps every log line, every raw record and every formatted exception."""

    def __init__(self) -> None:
        super().__init__(level=logging.DEBUG)
        self.setFormatter(JsonFormatter())
        self.lines: list[str] = []
        self.everything: list[str] = []

    def emit(self, record: logging.LogRecord) -> None:
        self.lines.append(self.format(record))
        # Also the pieces a different formatter could print: message, arguments, exception.
        self.everything.append(
            " ".join(
                [
                    record.getMessage(),
                    repr(record.args),
                    repr(record.__dict__.get("log_fields")),
                    logging.Formatter().formatException(record.exc_info) if record.exc_info else "",
                    record.exc_text or "",
                ]
            )
        )


@pytest.fixture
def captured_logs() -> Iterator[Capture]:
    """Captures what the application's logger and the root logger (so, everything) write."""
    capture = Capture()
    app_logger = logging.getLogger(LOGGER_NAME)
    root = logging.getLogger()
    old_level, old_propagate = app_logger.level, app_logger.propagate
    app_logger.setLevel(logging.DEBUG)
    app_logger.propagate = False
    app_logger.addHandler(capture)
    root.addHandler(capture)
    yield capture
    root.removeHandler(capture)
    app_logger.removeHandler(capture)
    app_logger.setLevel(old_level)
    app_logger.propagate = old_propagate


@pytest.fixture
def client(captured_logs: Capture) -> TestClient:
    return TestClient(build_app())
