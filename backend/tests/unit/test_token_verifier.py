"""Token verifier tests. Keys are generated locally, so no Docker or identity provider is needed."""

import base64
import hashlib
import hmac
import json
import threading
import time
from dataclasses import dataclass
from http.server import BaseHTTPRequestHandler, HTTPServer
from typing import Any, Self

import jwt
import pytest
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import ec, rsa
from jwt.algorithms import ECAlgorithm, RSAAlgorithm

from app.core.token_verifier import (
    JwtTokenVerifier,
    KeysUnavailable,
    TokenRejected,
    VerifiedClaims,
    VerifierSettings,
    claims_from_payload,
)

ISSUER = "http://localhost:8080/thoughtlog"
AUDIENCE = "thoughtlog-api"
JWKS_URL = "http://idp:8080/thoughtlog/jwks"  # another host name than the issuer, as in containers
USER = "00000000-0000-7000-8000-000000000a21"
CLINIC = "00000000-0000-7000-8000-000000000a00"


@dataclass
class TestKey:
    __test__ = False
    kid: str
    private: rsa.RSAPrivateKey

    @property
    def jwk(self) -> dict[str, Any]:
        document = json.loads(RSAAlgorithm.to_jwk(self.private.public_key()))
        return {**document, "kid": self.kid, "use": "sig", "alg": "RS256"}


def make_key(kid: str) -> TestKey:
    return TestKey(kid, rsa.generate_private_key(public_exponent=65537, key_size=2048))


@pytest.fixture(scope="module")
def key_a() -> TestKey:
    return make_key("key-a")


@pytest.fixture(scope="module")
def key_b() -> TestKey:
    return make_key("key-b")


@pytest.fixture(scope="module")
def rogue() -> TestKey:
    return make_key("key-a")  # the same key ID as key_a, but not the provider's key


class FakeProvider:
    """A key set that tests can change, and a count of how often it was fetched."""

    def __init__(self, *keys: TestKey) -> None:
        self.keys = list(keys)
        self.fetched_urls: list[str] = []

    def __call__(self, url: str) -> dict[str, Any]:
        self.fetched_urls.append(url)
        return {"keys": [key.jwk for key in self.keys]}


def payload(**changes: Any) -> dict[str, Any]:
    now = int(time.time())
    base: dict[str, Any] = {
        "iss": ISSUER,
        "aud": AUDIENCE,
        "sub": USER,
        "role": "patient",
        "clinic_id": CLINIC,
        "name": "Test Patient A1",
        "iat": now,
        "nbf": now,
        "exp": now + 3600,
    }
    base.update(changes)
    return {name: value for name, value in base.items() if value is not None}


def sign(key: TestKey, claims: dict[str, Any] | None = None, *, kid: str | None = None) -> str:
    return jwt.encode(
        claims if claims is not None else payload(),
        key.private,
        algorithm="RS256",
        headers={"kid": kid if kid is not None else key.kid},
    )


def verifier(provider: FakeProvider, issuer: str = ISSUER, audience: str = AUDIENCE) -> JwtTokenVerifier:
    return JwtTokenVerifier(VerifierSettings(issuer, audience, JWKS_URL), fetch=provider)


def reason_of(verify: JwtTokenVerifier, token: str) -> str:
    with pytest.raises(TokenRejected) as rejected:
        verify.verify(token)
    return rejected.value.reason


# --- the accepted token -----------------------------------------------------------------


def test_a_good_token_gives_the_verified_claims(key_a: TestKey) -> None:
    claims = verifier(FakeProvider(key_a)).verify(sign(key_a))
    assert claims == VerifiedClaims(user_id=USER, role="patient", clinic_id=CLINIC)


def test_keys_come_from_the_key_url_not_the_issuer(key_a: TestKey) -> None:
    provider = FakeProvider(key_a)
    verifier(provider).verify(sign(key_a))
    assert provider.fetched_urls == [JWKS_URL]


def test_keys_are_cached_between_tokens(key_a: TestKey) -> None:
    provider = FakeProvider(key_a)
    verify = verifier(provider)
    for _ in range(3):
        verify.verify(sign(key_a))
    assert len(provider.fetched_urls) == 1


# --- the six required rejections, and the others -------------------------------------------


def test_a_missing_token(key_a: TestKey) -> None:
    verify = verifier(FakeProvider(key_a))
    assert reason_of(verify, "") == "missing_token"
    assert reason_of(verify, "   ") == "missing_token"


@pytest.mark.parametrize("token", ["not-a-token", "a.b.c", "only.two", "💥"])
def test_a_malformed_token(key_a: TestKey, token: str) -> None:
    assert reason_of(verifier(FakeProvider(key_a)), token) == "malformed"


def test_a_bad_signature(key_a: TestKey, rogue: TestKey) -> None:
    token = sign(rogue)  # same key ID, signed by another key
    assert reason_of(verifier(FakeProvider(key_a)), token) == "bad_signature"


def test_a_tampered_token_is_a_bad_signature(key_a: TestKey) -> None:
    head, _body, signature = sign(key_a).split(".")
    forged = payload(role="operator", clinic_id=None)
    forged_body = base64.urlsafe_b64encode(json.dumps(forged).encode()).rstrip(b"=").decode()
    assert reason_of(verifier(FakeProvider(key_a)), f"{head}.{forged_body}.{signature}") == "bad_signature"


def test_the_wrong_issuer(key_a: TestKey) -> None:
    token = sign(key_a, payload(iss="http://localhost:9999/other"))
    assert reason_of(verifier(FakeProvider(key_a)), token) == "wrong_issuer"


@pytest.mark.parametrize("issuer", [ISSUER + "/", ISSUER.replace("localhost", "idp"), ISSUER.upper()])
def test_the_issuer_must_match_exactly(key_a: TestKey, issuer: str) -> None:
    assert reason_of(verifier(FakeProvider(key_a)), sign(key_a, payload(iss=issuer))) == "wrong_issuer"


def test_a_missing_issuer_is_a_wrong_issuer(key_a: TestKey) -> None:
    assert reason_of(verifier(FakeProvider(key_a)), sign(key_a, payload(iss=None))) == "wrong_issuer"


def test_the_wrong_audience(key_a: TestKey) -> None:
    token = sign(key_a, payload(aud="another-api"))
    assert reason_of(verifier(FakeProvider(key_a)), token) == "wrong_audience"


def test_an_expired_token(key_a: TestKey) -> None:
    now = int(time.time())
    token = sign(key_a, payload(iat=now - 7200, nbf=now - 7200, exp=now - 120))
    assert reason_of(verifier(FakeProvider(key_a)), token) == "expired"


def test_a_token_just_expired_is_accepted_within_the_clock_skew(key_a: TestKey) -> None:
    token = sign(key_a, payload(exp=int(time.time()) - 30))
    assert verifier(FakeProvider(key_a)).verify(token).user_id == USER


def test_a_token_that_is_not_valid_yet(key_a: TestKey) -> None:
    token = sign(key_a, payload(nbf=int(time.time()) + 300))
    assert reason_of(verifier(FakeProvider(key_a)), token) == "not_yet_valid"


def test_a_token_valid_in_a_few_seconds_is_accepted_within_the_clock_skew(key_a: TestKey) -> None:
    token = sign(key_a, payload(nbf=int(time.time()) + 30))
    assert verifier(FakeProvider(key_a)).verify(token).user_id == USER


def test_a_token_without_an_expiry_is_refused(key_a: TestKey) -> None:
    assert reason_of(verifier(FakeProvider(key_a)), sign(key_a, payload(exp=None))) == "missing_claim"


# --- keys: unknown key ID, one refresh, rotation ----------------------------------------------


def test_an_unknown_key_id_refreshes_the_keys_once_then_is_refused(key_a: TestKey, key_b: TestKey) -> None:
    provider = FakeProvider(key_a)
    verify = verifier(provider)
    verify.verify(sign(key_a))  # first load
    assert reason_of(verify, sign(key_b)) == "unknown_key_id"
    assert len(provider.fetched_urls) == 2  # the first load and exactly one refresh


def test_a_new_key_is_found_by_the_refresh(key_a: TestKey, key_b: TestKey) -> None:
    provider = FakeProvider(key_a)
    verify = verifier(provider)
    verify.verify(sign(key_a))
    provider.keys = [key_a, key_b]  # the provider rotated its keys
    assert verify.verify(sign(key_b)).user_id == USER


def test_a_token_without_a_key_id_is_refused(key_a: TestKey) -> None:
    token = jwt.encode(payload(), key_a.private, algorithm="RS256")  # no kid header
    assert reason_of(verifier(FakeProvider(key_a)), token) == "unknown_key_id"


def test_unreachable_keys_are_not_a_bad_token(key_a: TestKey) -> None:
    def broken(url: str) -> dict[str, Any]:
        raise KeysUnavailable("OSError")

    verify = JwtTokenVerifier(VerifierSettings(ISSUER, AUDIENCE, JWKS_URL), fetch=broken)
    with pytest.raises(KeysUnavailable):
        verify.verify(sign(key_a))


class FakeClock:
    def __init__(self) -> None:
        self.now = 1000.0

    def __call__(self) -> float:
        return self.now


def timed_verifier(provider: FakeProvider, clock: FakeClock) -> JwtTokenVerifier:
    return JwtTokenVerifier(VerifierSettings(ISSUER, AUDIENCE, JWKS_URL), fetch=provider, clock=clock)


def test_a_withdrawn_key_stops_working_after_an_hour(key_a: TestKey, key_b: TestKey) -> None:
    provider, clock = FakeProvider(key_a), FakeClock()
    verify = timed_verifier(provider, clock)
    verify.verify(sign(key_a))
    provider.keys = [key_b]  # the provider withdrew key_a
    clock.now += 3599
    assert verify.verify(sign(key_a)).user_id == USER
    clock.now += 1
    assert reason_of(verify, sign(key_a)) == "unknown_key_id"


def test_made_up_key_ids_cause_one_download_in_30_seconds(key_a: TestKey) -> None:
    provider, clock = FakeProvider(key_a), FakeClock()
    verify = timed_verifier(provider, clock)
    for number in range(100):
        assert reason_of(verify, sign(key_a, kid=f"junk-{number}")) == "unknown_key_id"
    assert len(provider.fetched_urls) == 2  # the first load and one refresh
    clock.now += 30
    assert reason_of(verify, sign(key_a, kid="junk-again")) == "unknown_key_id"
    assert len(provider.fetched_urls) == 3


def test_a_failed_refresh_stays_a_key_problem_until_the_next_try(key_a: TestKey, key_b: TestKey) -> None:
    provider, clock = FakeProvider(key_a), FakeClock()
    down = False

    def fetch(url: str) -> dict[str, Any]:
        if down:
            raise KeysUnavailable("OSError")
        return provider(url)

    verify = JwtTokenVerifier(VerifierSettings(ISSUER, AUDIENCE, JWKS_URL), fetch=fetch, clock=clock)
    verify.verify(sign(key_a))
    down = True
    for _ in range(2):
        with pytest.raises(KeysUnavailable):
            verify.verify(sign(key_b))
    assert verify.verify(sign(key_a)).user_id == USER  # cached keys still work
    down, provider.keys = False, [key_a, key_b]
    clock.now += 30
    assert verify.verify(sign(key_b)).user_id == USER


def test_a_key_that_is_not_rsa_is_ignored(key_a: TestKey) -> None:
    public = ec.generate_private_key(ec.SECP256R1()).public_key()
    ec_jwk = {**json.loads(ECAlgorithm.to_jwk(public)), "kid": "ec-key", "use": "sig"}

    def fetch(url: str) -> dict[str, Any]:
        return {"keys": [key_a.jwk, ec_jwk]}

    verify = JwtTokenVerifier(VerifierSettings(ISSUER, AUDIENCE, JWKS_URL), fetch=fetch)
    assert reason_of(verify, sign(key_a, kid="ec-key")) == "unknown_key_id"


# --- algorithms ---------------------------------------------------------------------------


def test_the_none_algorithm_is_refused(key_a: TestKey) -> None:
    token = jwt.encode(payload(), "", algorithm="none", headers={"kid": key_a.kid})
    assert reason_of(verifier(FakeProvider(key_a)), token) == "disallowed_algorithm"


def test_a_shared_secret_algorithm_with_the_public_key_is_refused(key_a: TestKey) -> None:
    # The classic attack: sign with HMAC, using the public key (which anyone can fetch) as the
    # secret. PyJWT refuses to build such a token, so it is made by hand here.
    public_pem = key_a.private.public_key().public_bytes(
        serialization.Encoding.PEM, serialization.PublicFormat.SubjectPublicKeyInfo
    )

    def b64(data: bytes) -> bytes:
        return base64.urlsafe_b64encode(data).rstrip(b"=")

    signing_input = (
        b64(json.dumps({"alg": "HS256", "typ": "JWT", "kid": key_a.kid}).encode())
        + b"."
        + b64(json.dumps(payload()).encode())
    )
    signature = b64(hmac.new(public_pem, signing_input, hashlib.sha256).digest())
    token = (signing_input + b"." + signature).decode()
    assert reason_of(verifier(FakeProvider(key_a)), token) == "disallowed_algorithm"


# --- the claims -----------------------------------------------------------------------------


def test_the_roles_and_the_clinic(key_a: TestKey) -> None:
    verify = verifier(FakeProvider(key_a))
    therapist = verify.verify(sign(key_a, payload(role="therapist")))
    assert (therapist.role, therapist.clinic_id) == ("therapist", CLINIC)
    operator = verify.verify(sign(key_a, payload(role="operator", clinic_id=None)))
    assert (operator.role, operator.clinic_id) == ("operator", None)


def test_an_operator_never_has_a_clinic(key_a: TestKey) -> None:
    token = sign(key_a, payload(role="operator"))  # the token names a clinic anyway
    assert verifier(FakeProvider(key_a)).verify(token).clinic_id is None


@pytest.mark.parametrize(
    "changes",
    [
        {"sub": None},
        {"sub": ""},
        {"role": None},
        {"role": "clinic_admin"},
        {"role": "pipeline_worker"},
        {"role": "patient", "clinic_id": None},
        {"role": "therapist", "clinic_id": None},
        {"role": "therapist", "clinic_id": ""},
    ],
)
def test_a_token_without_a_usable_user_role_or_clinic(key_a: TestKey, changes: dict[str, Any]) -> None:
    assert reason_of(verifier(FakeProvider(key_a)), sign(key_a, payload(**changes))) == "missing_claim"


def test_the_claim_mapping_is_one_function() -> None:
    claims = claims_from_payload({"sub": "u1", "role": "therapist", "clinic_id": "c1"})
    assert claims == VerifiedClaims("u1", "therapist", "c1")


# --- configuration only -----------------------------------------------------------------------


def test_the_issuer_settings_switch_with_no_code_change(key_a: TestKey, key_b: TestKey) -> None:
    """A second identity provider: another issuer, audience, key URL and key set."""
    first = JwtTokenVerifier(VerifierSettings(ISSUER, AUDIENCE, JWKS_URL), fetch=FakeProvider(key_a))
    other_issuer = "https://example-tenant.ciamlogin.com/tenant-id/v2.0"
    second_provider = FakeProvider(key_b)
    second = JwtTokenVerifier(
        VerifierSettings(other_issuer, "api://thoughtlog", "https://example.test/discovery/keys"),
        fetch=second_provider,
    )
    token_first = sign(key_a)
    token_second = sign(key_b, payload(iss=other_issuer, aud="api://thoughtlog"))

    assert first.verify(token_first).user_id == USER
    assert second.verify(token_second).user_id == USER
    assert reason_of(first, token_second) in {"unknown_key_id", "wrong_issuer"}
    assert reason_of(second, token_first) in {"unknown_key_id", "wrong_issuer"}
    assert set(second_provider.fetched_urls) == {"https://example.test/discovery/keys"}


def test_settings_come_from_the_three_variables_only() -> None:
    settings = VerifierSettings.from_environment(
        {"AUTH_ISSUER": ISSUER, "AUTH_AUDIENCE": AUDIENCE, "AUTH_JWKS_URL": JWKS_URL}
    )
    assert settings == VerifierSettings(ISSUER, AUDIENCE, JWKS_URL)
    with pytest.raises(ValueError, match="AUTH_AUDIENCE"):
        VerifierSettings.from_environment({"AUTH_ISSUER": ISSUER, "AUTH_JWKS_URL": JWKS_URL})


# --- nothing leaks ------------------------------------------------------------------------------


def test_a_rejection_carries_only_a_reason_never_the_token(key_a: TestKey) -> None:
    token = sign(key_a, payload(aud="another-api"))
    with pytest.raises(TokenRejected) as rejected:
        verifier(FakeProvider(key_a)).verify(token)
    shown = f"{rejected.value!s} {rejected.value!r} {rejected.value.args}"
    assert token not in shown and USER not in shown and CLINIC not in shown
    assert rejected.value.reason == "wrong_audience"


def test_an_unknown_reason_cannot_be_raised() -> None:
    with pytest.raises(ValueError):
        TokenRejected("because I said so")


# --- the real download (a tiny local web server, no outside network) ------------------------------


class _KeyServer:
    def __init__(self, body: bytes, status: int = 200) -> None:
        outer_body, outer_status = body, status

        class Handler(BaseHTTPRequestHandler):
            def do_GET(self) -> None:
                self.send_response(outer_status)
                self.send_header("Content-Type", "application/json")
                self.end_headers()
                self.wfile.write(outer_body)

            def log_message(self, format: str, *args: Any) -> None:
                pass

        self.server = HTTPServer(("127.0.0.1", 0), Handler)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)

    @property
    def url(self) -> str:
        return f"http://127.0.0.1:{self.server.server_port}/jwks"

    def __enter__(self) -> Self:
        self.thread.start()
        return self

    def __exit__(self, *exc: object) -> None:
        self.server.shutdown()
        self.server.server_close()


def test_keys_are_downloaded_from_the_key_url(key_a: TestKey) -> None:
    with _KeyServer(json.dumps({"keys": [key_a.jwk]}).encode()) as server:
        verify = JwtTokenVerifier(VerifierSettings(ISSUER, AUDIENCE, server.url))
        assert verify.verify(sign(key_a)).user_id == USER


@pytest.mark.parametrize("body", [b"not json", b'{"nothing": []}', b'{"keys": [{"kty": "nope"}]}'])
def test_a_bad_key_document_is_a_key_problem_not_a_bad_token(key_a: TestKey, body: bytes) -> None:
    with _KeyServer(body) as server:
        verify = JwtTokenVerifier(VerifierSettings(ISSUER, AUDIENCE, server.url))
        with pytest.raises(KeysUnavailable):
            verify.verify(sign(key_a))


class _RawServer(_KeyServer):
    """Sends the given bytes as the whole HTTP reply, then closes the connection."""

    def __init__(self, reply: bytes) -> None:
        class Handler(BaseHTTPRequestHandler):
            def do_GET(self) -> None:
                self.wfile.write(reply)
                self.close_connection = True

        self.server = HTTPServer(("127.0.0.1", 0), Handler)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)


@pytest.mark.parametrize(
    "reply",
    [
        b"HTTP/1.1 200 OK\r\nContent-Length: 500\r\n\r\n{\"keys\": [",  # cut off
        b"this is not HTTP\r\n\r\n",
    ],
)
def test_a_broken_http_reply_is_a_key_problem(key_a: TestKey, reply: bytes) -> None:
    with _RawServer(reply) as server:
        verify = JwtTokenVerifier(VerifierSettings(ISSUER, AUDIENCE, server.url))
        with pytest.raises(KeysUnavailable):
            verify.verify(sign(key_a))


def test_an_unreachable_key_url_is_a_key_problem(key_a: TestKey) -> None:
    verify = JwtTokenVerifier(VerifierSettings(ISSUER, AUDIENCE, "http://127.0.0.1:1/jwks"))
    with pytest.raises(KeysUnavailable):
        verify.verify(sign(key_a))


def test_a_key_url_that_is_not_http_is_refused(key_a: TestKey) -> None:
    verify = JwtTokenVerifier(VerifierSettings(ISSUER, AUDIENCE, "file:///etc/passwd"))
    with pytest.raises(KeysUnavailable):
        verify.verify(sign(key_a))
