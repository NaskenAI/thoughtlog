# backend/

The ThoughtLog API and its modules.

Stack (spec section 9): Python 3.12, FastAPI, Pydantic v2, SQLAlchemy 2 and Alembic, with the psycopg 3 PostgreSQL driver. Tests use pytest and pytest-cov; ruff lints; mypy checks types.

## Decisions

- **Synchronous SQLAlchemy.** Every database call is an ordinary function call, so transactions, the row-level security settings and the tests read from top to bottom. Never mix in asynchronous sessions.
- **uv** manages dependencies. `uv.lock` is committed, and the pipeline uses the same tool.
- **mypy** is the one type checker.
- **Poe the Poet** is the one task runner. Its tasks are defined in `pyproject.toml`, so the commands below are the same ones CI runs.

## Install

You need Python 3.12 and [uv](https://docs.astral.sh/uv/). Integration tests also need PostgreSQL 16.

```bash
cd backend
uv sync
```

## Commands

Run each one from `backend/`.

| Command | What it does |
| --- | --- |
| `uv run python -m poethepoet lint` | Lints with ruff |
| `uv run python -m poethepoet typecheck` | Checks types with mypy |
| `uv run python -m poethepoet test` | Runs the tests with coverage |
| `uv run python -m poethepoet migrate` | Applies database migrations |
| `uv run python -m poethepoet seed` | Seeds the database (placeholder for now) |
| `uv run python -m poethepoet run` | Starts the API locally |

## Settings

Local settings live in `backend/.env`, which is git-ignored. Copy `.env.example` to `.env` and fill it in. The task runner loads it for every command.

| Variable | Used for |
| --- | --- |
| `DATABASE_URL` | The application role. Used by the API and by integration tests. |
| `DATABASE_MIGRATION_URL` | The owner role. Used only by migrations. |

## Tests

- `tests/unit/` holds plain-module tests. They need no database.
- `tests/integration/` holds tests against a real PostgreSQL 16. They read the database address from `DATABASE_URL`, so they run unchanged against a native PostgreSQL, the local stack or the CI database. They are skipped when `DATABASE_URL` is not set.

## Layout

| Path | What it holds |
| --- | --- |
| `app/api/` | Routers |
| `app/core/` | Settings, logging and sign-in checks |
| `app/db/` | Models, sessions and migrations |
| `app/services/` | Business logic |
| `tests/unit/` | Tests that need no database |
| `tests/integration/` | Tests against PostgreSQL |

## Module interfaces (proposal, task B3)

Two modules that Sumukha's endpoints use. They are written in milestone C (tasks C5 and C6) and wired into the app in milestone D (task D6). This section is the proposal for the milestone B walkthrough. Module names are proposed; they live in `app/core/` as the layout above says.

### Token verifier (`app/core/token_verifier.py`)

Bearer token in; verified claims or a typed error out. It never touches the database. Checking that the user exists is task D7.

```python
@dataclass(frozen=True)
class VerifiedClaims:
    user_id: str
    role: Literal["patient", "therapist", "operator"]
    clinic_id: str | None

class TokenRejected(Exception):
    reason: str  # one of the reason codes below

class TokenVerifier(Protocol):
    def verify(self, bearer_token: str) -> VerifiedClaims:
        """Return verified claims, or raise TokenRejected or KeysUnavailable."""
```

Rules:

- It checks the signature against the provider's published keys, the issuer, the audience, expiry and not-before.
- It is configured only by `AUTH_ISSUER`, `AUTH_AUDIENCE` and `AUTH_JWKS_URL`.
- Moving to Microsoft Entra External ID is not only a settings change. Users are linked by `app_user.entra_object_id` (spec section 12), which is Entra's [`oid` claim](https://learn.microsoft.com/en-us/entra/identity-platform/access-token-claims-reference). Entra's `sub` is a different identifier, one per application. So for Azure, `claims_from_payload` must read `oid`, and task D7 must look the user up by `entra_object_id`. `sub` is right for the mock identity provider.
- The issuer is compared as an exact string. Keys come from the key URL, which can use a different host name inside containers.
- Only the signing algorithm the provider uses is accepted (RS256 is typical; to confirm in Sriranjini's local stack design), and never `none`.
- Clock skew allowance for expiry and not-before: 60 seconds (proposed).
- The provider's RSA keys are cached for at most one hour (proposed), so a withdrawn key stops working. Other key types are ignored.
- A token with an unknown key ID refreshes the keys, at most once every 30 seconds (proposed).
- If the keys cannot be fetched, the verifier raises `KeysUnavailable`.
- Reason codes: `missing_token`, `malformed`, `bad_signature`, `wrong_issuer`, `wrong_audience`, `expired`, `not_yet_valid`, `unknown_key_id`, `disallowed_algorithm`, and `missing_claim` (proposed, below).
- The app turns every `TokenRejected` into a 401 with one generic error code, `auth.token_rejected` (proposed). The reason code goes to the log, not to the caller.
- The mapping from raw token claims to `VerifiedClaims` sits in one function, so changing a claim name touches one place.

What the app does with each outcome (proposed):

| Outcome | HTTP status | Error code | Where |
| --- | --- | --- | --- |
| Any `TokenRejected` reason: `missing_token`, `malformed`, `bad_signature`, `wrong_issuer`, `wrong_audience`, `expired`, `not_yet_valid`, `unknown_key_id`, `disallowed_algorithm`, `missing_claim` | 401 | `auth.token_rejected` | the verifier, task C6 |
| `KeysUnavailable`: the provider's keys cannot be fetched | 503 | `auth.keys_unavailable` (to be added to the error registry) | the verifier, task C6 |
| Valid token, but no matching user in the database | 403 | `auth.user_unknown` | users and roles, task D7 |
| Valid user, role not allowed for this endpoint | 403, or 404 when the caller may not know the resource exists (spec section 13) | the endpoint's own code, or `auth.forbidden` | role checks, task D7 |

The verifier raises only `TokenRejected` and `KeysUnavailable`. The last two rows are not its job. All four codes are new, so they go in the error registry (task C5).

For the app factory (task D6): outside local development and CI, the API must refuse to start with an `http://` key URL or a `localhost` issuer.

Open points for the walkthrough:

1. **Operators have no clinic.** Proposal: `clinic_id` is `None` for operators only, and nothing else changes for them. A patient or therapist token with no clinic is rejected with `missing_claim`, so it gets the 401 above. Handlers can rely on `clinic_id` being set for those two roles.
2. **Who calls the API.** In v1 three roles call the endpoints: patient (the Android app), therapist (the web app) and operator (the admin endpoints; the clinic administrator role is held by an operator). The pipeline worker is a service identity and does not call the API with a user token, so it is not in `role`. Proposal: `role` stays these three, and `clinic_admin` is added if that role ever becomes a separate person.
3. **Claim names and the exact issuer string** come from the local stack design (Sriranjini's question 7). The verifier follows whatever is agreed.
4. **The 403 for an unknown user** is my proposal. Spec section 13 only says 404 for resources the caller may not know exist, and 403 otherwise. Sandesh decides, since it is a sign-in rule.

**Built in C6 (for Sumukha to confirm)**

The verifier is in `app/core/token_verifier.py`, with tests in `tests/unit/test_token_verifier.py`. It follows the rules above. These are the choices the code made:

- **Library.** PyJWT with the `crypto` extra (new dependency, which brings `cryptography`). Keys are downloaded with the standard library, so the verifier stays synchronous like the rest of the backend.
- **Settings.** `VerifierSettings(issuer, audience, jwks_url)`, built from `AUTH_ISSUER`, `AUTH_AUDIENCE` and `AUTH_JWKS_URL` with `from_environment`. Nothing else configures it.
- **Order of checks.** The algorithm first (only `RS256`; `none` and a shared-secret algorithm are refused before any key is used), then the key ID, then the signature, then the claims. So a bad signature is reported before an expired token.
- **Reason codes** map as in the table above. Two the proposal did not spell out: a token with no `iss` is `wrong_issuer`, with no `aud` is `wrong_audience`; a token with no `exp` is `missing_claim`. A role outside the three is `missing_claim` too. `nbf` is checked when it is there.
- **Operators.** `clinic_id` is `None` for an operator even if the token names a clinic.
- **Keys.** RSA keys only, cached by key ID for at most an hour. A token with an unknown key ID refreshes them, at most once every 30 seconds; in between it is `unknown_key_id` without a download. A failed download also counts, and until the next try an unknown key ID raises `KeysUnavailable`.
- **Keys not reachable.** This includes a cut-off or invalid HTTP reply. It is **not** a `TokenRejected`: it raises `KeysUnavailable`, and the app (D7) answers 503 (decided by Sandesh on pull request 47). A 401 would say the token is bad, and signing in again would not help. Cached keys older than an hour are not used.
- **Logging.** The module logs nothing, and a `TokenRejected` holds only its reason code.

### HTTP plumbing

Three small modules, with no database. Task C5.

**Request ID (`app/core/request_id.py`).**

- An incoming `X-Request-Id` is accepted only if it matches `^[A-Za-z0-9-]{1,64}$`. Otherwise a new one is created. This prevents log injection.
- The ID is returned in `X-Request-Id` on every response, errors included.
- It is held in a context variable, so logging and audit read it with `get_request_id()`.

**Errors (`app/core/errors.py`).**

- Errors are RFC 9457 problem details with the media type `application/problem+json` and the fields `type`, `title`, `status`, `code` and `request_id`. They never contain patient content.
- One registry maps each machine code to its status and title. Spec section 13 gives the first codes: `entry.not_found`, `packet.range_too_large`, `share.hash_mismatch`. Added so far: `auth.token_rejected` and `idempotency.key_reused` (both proposed).
- Handlers raise `ApiError("entry.not_found")`. An unknown exception becomes a 500 with the code `server.error` and no detail.
- Request validation errors keep the field path and drop the submitted value, because FastAPI's default response echoes the input, which can be entry text.

**Logging (`app/core/logging.py`).**

- One JSON line per request, with fields from an allow-list: request ID, method, route template, status, duration and user ID. A helper `log_event(event, **fields)` rejects any field not on the list, so text cannot slip in by accident.
- Request and response bodies, query parameters and SQL parameters are never logged. For an exception only its class name and the request ID are logged, not its message.
- Test (task C5): a request carrying a known piece of entry text must not leave that text in any captured log line.

The app factory (task D6) installs the token verifier and these three modules in one place, so any of them can be replaced without touching handlers.

### Confirmation (task B3)

This section was merged into `main` as draft 1 on 8 December 2026, before Sumukha had confirmed it. The confirmation is still pending.

- [ ] Sumukha: the interfaces are clear enough to build the endpoints on. His three questions on pull request 20 were answered in the text above; he has not yet replied.
- [ ] Open point 4 (the 403 for an unknown user) is decided by Sandesh at the walkthrough, and the decision is written here.
