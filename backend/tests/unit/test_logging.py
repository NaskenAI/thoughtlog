import json
import logging

import pytest
from fastapi.testclient import TestClient

from app.core.logging import ALLOWED_FIELDS, JsonFormatter, log_event
from app.core.request_id import REQUEST_ID_HEADER
from tests.unit.conftest import Capture

KNOWN_TEXT = "Entry text 7f3a: my cousin and I talked about the rent and the new flat"


def test_log_event_refuses_a_field_that_is_not_on_the_list() -> None:
    with pytest.raises(ValueError, match="text"):
        log_event("request", text="anything")
    assert "text" not in ALLOWED_FIELDS and "body" not in ALLOWED_FIELDS


def test_a_request_writes_one_json_line_with_the_allowed_fields(
    client: TestClient, captured_logs: Capture
) -> None:
    client.get("/entries/some-id", headers={REQUEST_ID_HEADER: "log-1"})
    (line,) = captured_logs.lines
    record = json.loads(line)
    assert set(record) <= ALLOWED_FIELDS | {"time", "level", "event"}
    assert record["event"] == "request"
    assert record["request_id"] == "log-1"
    assert record["method"] == "GET"
    assert record["status"] == 404
    assert record["user_id"] == "11111111-1111-1111-1111-111111111111"
    assert isinstance(record["duration_ms"], float)


def test_the_route_is_the_template_not_the_real_path(
    client: TestClient, captured_logs: Capture
) -> None:
    client.get("/entries/an-id-from-the-caller")
    record = json.loads(captured_logs.lines[0])
    assert record["route"] == "/entries/{entry_id}"
    assert "an-id-from-the-caller" not in captured_logs.lines[0]


def test_an_unmatched_route_is_logged_without_its_path(
    client: TestClient, captured_logs: Capture
) -> None:
    client.get("/some/path/with words")
    record = json.loads(captured_logs.lines[0])
    assert record["route"] == "unmatched" and record["status"] == 404


def test_an_exception_logs_its_class_and_not_its_message(
    client: TestClient, captured_logs: Capture
) -> None:
    client.get("/boom", params={"q": KNOWN_TEXT})
    record = json.loads(captured_logs.lines[0])
    assert record["status"] == 500
    assert record["error_class"] == "RuntimeError"
    assert KNOWN_TEXT not in captured_logs.lines[0]


def test_the_formatter_prints_no_traceback() -> None:
    try:
        raise RuntimeError(KNOWN_TEXT)
    except RuntimeError:
        import sys

        record = logging.LogRecord("thoughtlog", logging.ERROR, __file__, 1, "failed", None, sys.exc_info())
    assert KNOWN_TEXT not in JsonFormatter().format(record)


def test_known_entry_text_never_reaches_a_log_line(
    client: TestClient, captured_logs: Capture, capsys: pytest.CaptureFixture[str]
) -> None:
    """The text is sent in the body, the query, a header, the path and an exception message."""
    client.post("/notes", json={"text": KNOWN_TEXT})  # too long: a validation error
    client.post("/notes", json={"text": "ok", KNOWN_TEXT: "extra field"})
    client.get("/missing/" + KNOWN_TEXT.replace(" ", "%20"))
    client.get("/entries/" + KNOWN_TEXT.replace(" ", "%20"))
    client.get("/ok", params={"note": KNOWN_TEXT}, headers={"X-Note": KNOWN_TEXT})
    client.get("/boom", params={"q": KNOWN_TEXT})
    client.get("/teapot", params={"note": KNOWN_TEXT})

    assert len(captured_logs.lines) == 7
    everything = "\n".join(captured_logs.lines + captured_logs.everything)
    seen = capsys.readouterr()
    for piece in (KNOWN_TEXT, "7f3a", "cousin", "rent"):
        assert piece not in everything, piece
        assert piece not in seen.out + seen.err, piece
