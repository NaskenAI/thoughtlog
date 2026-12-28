import uuid

import pytest
from fastapi.testclient import TestClient

from app.core.request_id import REQUEST_ID_HEADER, accept_or_create, get_request_id


def test_a_request_without_an_id_gets_a_new_one(client: TestClient) -> None:
    response = client.get("/ok")
    new_id = response.headers[REQUEST_ID_HEADER]
    assert str(uuid.UUID(new_id)) == new_id


def test_a_safe_incoming_id_is_kept_and_seen_by_the_handler(client: TestClient) -> None:
    response = client.get("/ok", headers={REQUEST_ID_HEADER: "abc-123"})
    assert response.headers[REQUEST_ID_HEADER] == "abc-123"
    assert response.json() == {"request_id_seen_by_handler": "abc-123"}


@pytest.mark.parametrize(
    "incoming",
    [b"has spaces", b"under_score", b"x" * 65, b"semi;colon", "ünïcode".encode("latin-1"), b""],
)
def test_an_unsafe_incoming_id_is_replaced(client: TestClient, incoming: bytes) -> None:
    response = client.get("/ok", headers={REQUEST_ID_HEADER: incoming})
    assert response.headers[REQUEST_ID_HEADER].encode("latin-1") != incoming
    assert str(uuid.UUID(response.headers[REQUEST_ID_HEADER]))


def test_a_64_character_id_is_accepted() -> None:
    assert accept_or_create("a" * 64) == "a" * 64


def test_the_id_is_on_the_error_responses_too(client: TestClient) -> None:
    requests = {
        "api error": client.get("/entries/x", headers={REQUEST_ID_HEADER: "id-api"}),
        "validation": client.post("/notes", json={"nope": 1}, headers={REQUEST_ID_HEADER: "id-val"}),
        "no route": client.get("/missing", headers={REQUEST_ID_HEADER: "id-404"}),
        "wrong method": client.delete("/ok", headers={REQUEST_ID_HEADER: "id-405"}),
        "other http error": client.get("/teapot", headers={REQUEST_ID_HEADER: "id-418"}),
        "unexpected error": client.get("/boom", params={"q": "x"}, headers={REQUEST_ID_HEADER: "id-500"}),
    }
    expected = {"api error": "id-api", "validation": "id-val", "no route": "id-404",
                "wrong method": "id-405", "other http error": "id-418", "unexpected error": "id-500"}
    for name, response in requests.items():
        assert response.status_code >= 400, name
        assert response.headers[REQUEST_ID_HEADER] == expected[name], name
        assert response.json()["request_id"] == expected[name], name


def test_there_is_no_id_outside_a_request() -> None:
    assert get_request_id() is None
