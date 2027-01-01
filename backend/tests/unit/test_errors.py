import pytest
from fastapi.testclient import TestClient

from app.core.errors import ERROR_REGISTRY, ApiError, problem_body

FIELDS = {"type", "title", "status", "code", "request_id"}


def test_an_api_error_is_a_problem_details_response(client: TestClient) -> None:
    response = client.get("/entries/anything")
    assert response.status_code == 404
    assert response.headers["content-type"] == "application/problem+json"
    body = response.json()
    assert set(body) == FIELDS
    assert body["code"] == "entry.not_found"
    assert body["status"] == 404
    assert body["type"] == "urn:thoughtlog:error:entry.not_found"
    assert body["title"] == ERROR_REGISTRY["entry.not_found"].title


def test_every_registered_code_has_a_status_and_a_fixed_title() -> None:
    assert len(ERROR_REGISTRY) > 0
    for code, spec in ERROR_REGISTRY.items():
        assert code.count(".") == 1, code
        assert 400 <= spec.status <= 599, code
        assert spec.title and "{" not in spec.title, code
        assert set(problem_body(code, "id")) == FIELDS


def test_the_codes_the_spec_names_are_there() -> None:
    for code in ("entry.not_found", "packet.range_too_large", "share.hash_mismatch"):
        assert code in ERROR_REGISTRY


def test_unavailable_sign_in_keys_are_a_503_not_a_401() -> None:
    assert ERROR_REGISTRY["auth.keys_unavailable"].status == 503


def test_an_unregistered_code_cannot_be_raised() -> None:
    with pytest.raises(KeyError):
        ApiError("made.up")


def test_a_validation_error_keeps_the_path_and_drops_the_value(client: TestClient) -> None:
    response = client.post("/notes", json={"text": "x" * 41, "mood": "not a number"})
    assert response.status_code == 422
    body = response.json()
    assert body["code"] == "request.invalid"
    assert set(body) == FIELDS | {"errors"}
    paths = {tuple(error["loc"]) for error in body["errors"]}
    assert ("body", "text") in paths
    assert ("body", "mood") in paths
    assert all(set(error) == {"loc", "type"} for error in body["errors"])
    assert "x" * 41 not in response.text and "not a number" not in response.text


def test_a_field_name_chosen_by_the_caller_is_not_echoed(client: TestClient) -> None:
    response = client.post("/notes", json={"text": "fine", "my private words": 1})
    errors = response.json()["errors"]
    assert response.status_code == 422
    assert [error["loc"] for error in errors] == [["body", "*"]]
    assert "my private words" not in response.text


def test_an_unknown_route_and_a_wrong_method(client: TestClient) -> None:
    missing = client.get("/missing")
    assert (missing.status_code, missing.json()["code"]) == (404, "route.not_found")
    wrong = client.delete("/ok")
    assert (wrong.status_code, wrong.json()["code"]) == (405, "route.method_not_allowed")
    assert "GET" in wrong.headers["allow"]


def test_another_http_error_drops_its_detail(client: TestClient) -> None:
    response = client.get("/teapot")
    assert response.status_code == 418
    assert response.json()["code"] == "request.rejected"
    assert "detail text" not in response.text


def test_an_unexpected_error_is_a_500_with_no_detail(client: TestClient) -> None:
    response = client.get("/boom", params={"q": "SECRET words"})
    assert response.status_code == 500
    assert response.headers["content-type"] == "application/problem+json"
    assert response.json()["code"] == "server.error"
    assert "SECRET" not in response.text and "RuntimeError" not in response.text
