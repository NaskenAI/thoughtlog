"""Token verifier (task C6, proposal in README "Token verifier").

A bearer token goes in; verified claims or a typed error come out. It never touches the
database: checking that the user exists is task D7.

It checks the signature against the provider's published keys, then the issuer (an exact string
comparison), the audience, expiry and not-before. It is configured only by an issuer, an audience
and a key URL, so Microsoft Entra External ID replaces the mock identity provider without a code
change. The keys come from the key URL, which can use a different host name from the issuer
inside containers.

The mapping from the raw token claims to ``VerifiedClaims`` is in one function,
``claims_from_payload``, so a changed claim name touches one place.

Nothing here logs. A ``TokenRejected`` carries only a reason code, never the token or any claim.
"""

import json
import urllib.request
from collections.abc import Callable, Mapping
from dataclasses import dataclass
from typing import Any, Literal, Protocol, cast

import jwt
from jwt import PyJWK, PyJWKSet
from jwt.exceptions import (
    DecodeError,
    ExpiredSignatureError,
    ImmatureSignatureError,
    InvalidAudienceError,
    InvalidIssuerError,
    InvalidSignatureError,
    InvalidTokenError,
    MissingRequiredClaimError,
)

Role = Literal["patient", "therapist", "operator"]
ROLES: tuple[Role, ...] = ("patient", "therapist", "operator")

# Proposed (README): only the signing algorithm the provider uses. RS256 is typical, and the
# local stack design uses it. Never "none", and never a shared-secret algorithm.
ALLOWED_ALGORITHMS: tuple[str, ...] = ("RS256",)

# Proposed (README): 60 seconds of clock skew for expiry and not-before.
CLOCK_SKEW_SECONDS = 60

REASONS: frozenset[str] = frozenset(
    {
        "missing_token",
        "malformed",
        "bad_signature",
        "wrong_issuer",
        "wrong_audience",
        "expired",
        "not_yet_valid",
        "unknown_key_id",
        "disallowed_algorithm",
        "missing_claim",
    }
)


@dataclass(frozen=True)
class VerifiedClaims:
    user_id: str
    role: Role
    clinic_id: str | None


class TokenRejected(Exception):
    """The token cannot be trusted. The app turns every reason into one 401 (``auth.token_rejected``);
    the reason code goes to the log, not to the caller."""

    def __init__(self, reason: str) -> None:
        if reason not in REASONS:
            raise ValueError(f"{reason!r} is not a reason code")
        super().__init__(reason)
        self.reason = reason


class KeysUnavailable(Exception):
    """The provider's keys could not be fetched, so no token can be checked right now.

    This is a fault on our side or the provider's, not a bad token, so it is not a
    ``TokenRejected`` (README open point: the app should answer 503, not 401).
    """


@dataclass(frozen=True)
class VerifierSettings:
    """The only three settings the verifier has (``AUTH_ISSUER``, ``AUTH_AUDIENCE``, ``AUTH_JWKS_URL``)."""

    issuer: str
    audience: str
    jwks_url: str

    @classmethod
    def from_environment(cls, env: Mapping[str, str]) -> "VerifierSettings":
        try:
            return cls(
                issuer=env["AUTH_ISSUER"],
                audience=env["AUTH_AUDIENCE"],
                jwks_url=env["AUTH_JWKS_URL"],
            )
        except KeyError as missing:
            raise ValueError(f"{missing.args[0]} is not set") from None


class TokenVerifier(Protocol):
    def verify(self, bearer_token: str) -> VerifiedClaims:
        """Return verified claims, or raise TokenRejected."""
        ...


FetchJwks = Callable[[str], dict[str, Any]]


def fetch_jwks_over_http(url: str) -> dict[str, Any]:
    """Downloads the key set. Only http and https addresses are allowed."""
    if not url.startswith(("http://", "https://")):
        raise KeysUnavailable("the key URL must start with http:// or https://")
    try:
        with urllib.request.urlopen(url, timeout=5) as response:
            document = json.load(response)
    except (OSError, ValueError) as error:
        raise KeysUnavailable(type(error).__name__) from None
    if not isinstance(document, dict) or not isinstance(document.get("keys"), list):
        raise KeysUnavailable("the key URL did not return a key set")
    return cast(dict[str, Any], document)


class KeyCache:
    """The provider's keys by key ID. Refreshed once when a token carries an unknown key ID."""

    def __init__(self, jwks_url: str, fetch: FetchJwks = fetch_jwks_over_http) -> None:
        self._url = jwks_url
        self._fetch = fetch
        self._keys: dict[str, PyJWK] = {}
        self._loaded = False

    def _refresh(self) -> None:
        document = self._fetch(self._url)
        try:
            key_set = PyJWKSet.from_dict(document)
        except (jwt.PyJWKSetError, jwt.PyJWKError, ValueError) as error:
            raise KeysUnavailable(type(error).__name__) from None
        self._keys = {key.key_id: key for key in key_set.keys if key.key_id}
        self._loaded = True

    def get(self, key_id: str) -> PyJWK | None:
        """The key for ``key_id``; one refresh if it is not known; None if still not known."""
        if not self._loaded:
            self._refresh()
        key = self._keys.get(key_id)
        if key is None:
            self._refresh()
            key = self._keys.get(key_id)
        return key


def claims_from_payload(payload: Mapping[str, Any]) -> VerifiedClaims:
    """The one place that knows the claim names: ``sub``, ``role`` and ``clinic_id``.

    Rules (README, open point 1): the role must be one of the three. A patient or therapist
    token without a clinic is rejected, so handlers can rely on ``clinic_id`` for those two
    roles. Operators have no clinic, so ``clinic_id`` is None for them whatever the token says.
    """
    user_id = payload.get("sub")
    role = payload.get("role")
    clinic_id = payload.get("clinic_id")
    if not isinstance(user_id, str) or not user_id:
        raise TokenRejected("missing_claim")
    if role not in ROLES:
        raise TokenRejected("missing_claim")
    if role == "operator":
        return VerifiedClaims(user_id=user_id, role="operator", clinic_id=None)
    if not isinstance(clinic_id, str) or not clinic_id:
        raise TokenRejected("missing_claim")
    return VerifiedClaims(user_id=user_id, role=role, clinic_id=clinic_id)


class JwtTokenVerifier:
    def __init__(
        self,
        settings: VerifierSettings,
        fetch: FetchJwks = fetch_jwks_over_http,
        allowed_algorithms: tuple[str, ...] = ALLOWED_ALGORITHMS,
    ) -> None:
        self._settings = settings
        self._keys = KeyCache(settings.jwks_url, fetch)
        self._algorithms = list(allowed_algorithms)

    def verify(self, bearer_token: str) -> VerifiedClaims:
        token = (bearer_token or "").strip()
        if not token:
            raise TokenRejected("missing_token")

        try:
            header = jwt.get_unverified_header(token)
        except InvalidTokenError:
            raise TokenRejected("malformed") from None

        # The algorithm is checked before any key is used, so "none" and a shared-secret
        # algorithm (the public key used as a secret) are refused outright.
        if header.get("alg") not in self._algorithms:
            raise TokenRejected("disallowed_algorithm")
        key_id = header.get("kid")
        if not isinstance(key_id, str) or not key_id:
            raise TokenRejected("unknown_key_id")
        key = self._keys.get(key_id)
        if key is None:
            raise TokenRejected("unknown_key_id")

        try:
            payload = jwt.decode(
                token,
                key.key,
                algorithms=self._algorithms,
                issuer=self._settings.issuer,  # compared as an exact string
                audience=self._settings.audience,
                leeway=CLOCK_SKEW_SECONDS,
                options={"require": ["exp", "iss", "aud"], "verify_iat": False},
            )
        except ExpiredSignatureError:
            raise TokenRejected("expired") from None
        except ImmatureSignatureError:
            raise TokenRejected("not_yet_valid") from None
        except InvalidIssuerError:
            raise TokenRejected("wrong_issuer") from None
        except InvalidAudienceError:
            raise TokenRejected("wrong_audience") from None
        except InvalidSignatureError:
            raise TokenRejected("bad_signature") from None
        except MissingRequiredClaimError as missing:
            raise TokenRejected(_reason_for_missing(missing.claim)) from None
        except DecodeError:
            raise TokenRejected("malformed") from None
        except InvalidTokenError:
            raise TokenRejected("malformed") from None

        return claims_from_payload(payload)


def _reason_for_missing(claim: str) -> str:
    return {"iss": "wrong_issuer", "aud": "wrong_audience"}.get(claim, "missing_claim")
