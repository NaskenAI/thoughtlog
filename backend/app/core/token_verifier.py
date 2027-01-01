"""Token verifier (task C6, proposal in README "Token verifier").

A bearer token goes in; verified claims or a typed error come out. It never touches the
database: checking that the user exists is task D7.

It checks the signature against the provider's published keys, then the issuer (an exact string
comparison), the audience, expiry and not-before. It is configured only by an issuer, an audience
and a key URL. The keys come from the key URL, which can use a different host name from the issuer
inside containers.

The mapping from the raw token claims to ``VerifiedClaims`` is in one function,
``claims_from_payload``, so a changed claim name touches one place.

Moving to Microsoft Entra External ID needs a code change there: Entra links a user by its ``oid``
claim (``app_user.entra_object_id``, spec section 12). Its ``sub`` is different for each
application. ``sub`` is right for the mock identity provider.

Nothing here logs. A ``TokenRejected`` carries only a reason code, never the token or any claim.
"""

import http.client
import json
import threading
import time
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

# Proposed (README): keys are downloaded again after an hour, so a withdrawn key stops working.
MAX_KEY_AGE_SECONDS = 3600

# Proposed (README): unknown key IDs cause at most one extra download in this time. The key ID is
# read before the signature is checked, so anyone can make one up.
UNKNOWN_KEY_REFRESH_SECONDS = 30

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
    ``TokenRejected``: the app answers 503, not 401.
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
        """Return verified claims. Raise TokenRejected for a token that cannot be trusted, and
        KeysUnavailable when the provider's keys cannot be fetched."""
        ...


FetchJwks = Callable[[str], dict[str, Any]]
Clock = Callable[[], float]


def fetch_jwks_over_http(url: str) -> dict[str, Any]:
    """Downloads the key set. Only http and https addresses are allowed."""
    if not url.startswith(("http://", "https://")):
        raise KeysUnavailable("the key URL must start with http:// or https://")
    try:
        with urllib.request.urlopen(url, timeout=5) as response:
            document = json.load(response)
    except (OSError, ValueError, http.client.HTTPException) as error:
        raise KeysUnavailable(type(error).__name__) from None
    if not isinstance(document, dict) or not isinstance(document.get("keys"), list):
        raise KeysUnavailable("the key URL did not return a key set")
    return cast(dict[str, Any], document)


class KeyCache:
    """The provider's RSA keys by key ID.

    The keys are downloaded again when they are older than an hour, and when a token carries an
    unknown key ID, at most once every 30 seconds.
    """

    def __init__(
        self,
        jwks_url: str,
        fetch: FetchJwks = fetch_jwks_over_http,
        clock: Clock = time.monotonic,
    ) -> None:
        self._url = jwks_url
        self._fetch = fetch
        self._clock = clock
        self._keys: dict[str, PyJWK] = {}
        self._loaded_at: float | None = None
        self._unknown_refresh_at: float | None = None
        self._refresh_failed = False
        self._lock = threading.Lock()

    def _refresh(self) -> None:
        document = self._fetch(self._url)
        try:
            key_set = PyJWKSet.from_dict(document)
        except (jwt.PyJWKSetError, jwt.PyJWKError, ValueError) as error:
            raise KeysUnavailable(type(error).__name__) from None
        # Only RSA keys can check an RS256 signature.
        self._keys = {
            key.key_id: key for key in key_set.keys if key.key_id and key.key_type == "RSA"
        }
        self._loaded_at = self._clock()
        self._refresh_failed = False

    def get(self, key_id: str) -> PyJWK | None:
        """The key for ``key_id``, or None if the provider does not have it."""
        with self._lock:
            if self._loaded_at is None or self._clock() - self._loaded_at >= MAX_KEY_AGE_SECONDS:
                self._refresh()
            key = self._keys.get(key_id)
            if key is not None:
                return key
            last = self._unknown_refresh_at
            if last is None or self._clock() - last >= UNKNOWN_KEY_REFRESH_SECONDS:
                # Both are set before the download, so a failed one also counts.
                self._unknown_refresh_at = self._clock()
                self._refresh_failed = True
                self._refresh()
            elif self._refresh_failed:
                raise KeysUnavailable("the last key download failed")
            return self._keys.get(key_id)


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
        clock: Clock = time.monotonic,
    ) -> None:
        self._settings = settings
        self._keys = KeyCache(settings.jwks_url, fetch, clock)
        self._algorithms = list(allowed_algorithms)

    def verify(self, bearer_token: str) -> VerifiedClaims:
        """See ``TokenVerifier.verify``."""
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
