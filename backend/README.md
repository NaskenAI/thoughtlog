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
        """Return verified claims, or raise TokenRejected."""
```

Rules:

- It checks the signature against the provider's published keys, the issuer, the audience, expiry and not-before.
- It is configured only by `AUTH_ISSUER`, `AUTH_AUDIENCE` and `AUTH_JWKS_URL`, so Microsoft Entra External ID replaces the mock identity provider with no code change.
- The issuer is compared as an exact string. Keys come from the key URL, which can use a different host name inside containers.
- Only the signing algorithm the provider uses is accepted (RS256 is typical; to confirm in Sriranjini's local stack design), and never `none`.
- Clock skew allowance for expiry and not-before: 60 seconds (proposed).
- The provider's keys are cached and refreshed once when a token carries an unknown key ID.
- Reason codes: `missing_token`, `malformed`, `bad_signature`, `wrong_issuer`, `wrong_audience`, `expired`, `not_yet_valid`, `unknown_key_id`, `disallowed_algorithm`, and `missing_claim` (proposed, below).
- The app turns every `TokenRejected` into a 401 with one generic error code, `auth.token_rejected` (proposed). The reason code goes to the log, not to the caller.
- The mapping from raw token claims to `VerifiedClaims` sits in one function, so changing a claim name touches one place.

What the app does with each outcome (proposed):

| Outcome | HTTP status | Error code | Where |
| --- | --- | --- | --- |
| Any `TokenRejected` reason: `missing_token`, `malformed`, `bad_signature`, `wrong_issuer`, `wrong_audience`, `expired`, `not_yet_valid`, `unknown_key_id`, `disallowed_algorithm`, `missing_claim` | 401 | `auth.token_rejected` | the verifier, task C6 |
| Valid token, but no matching user in the database | 403 | `auth.user_unknown` | users and roles, task D7 |
| Valid user, role not allowed for this endpoint | 403, or 404 when the caller may not know the resource exists (spec section 13) | the endpoint's own code, or `auth.forbidden` | role checks, task D7 |

The verifier only ever raises `TokenRejected`. The other two rows are not its job. All three codes are new, so they go in the error registry (task C5).

Open points for the walkthrough:

1. **Operators have no clinic.** Proposal: `clinic_id` is `None` for operators only, and nothing else changes for them. A patient or therapist token with no clinic is rejected with `missing_claim`, so it gets the 401 above. Handlers can rely on `clinic_id` being set for those two roles.
2. **Who calls the API.** In v1 three roles call the endpoints: patient (the Android app), therapist (the web app) and operator (the admin endpoints; the clinic administrator role is held by an operator). The pipeline worker is a service identity and does not call the API with a user token, so it is not in `role`. Proposal: `role` stays these three, and `clinic_admin` is added if that role ever becomes a separate person.
3. **Claim names and the exact issuer string** come from the local stack design (Sriranjini's question 7). The verifier follows whatever is agreed.
4. **The 403 for an unknown user** is my proposal. Spec section 13 only says 404 for resources the caller may not know exist, and 403 otherwise. Sandesh decides, since it is a sign-in rule.

### HTTP plumbing

Three small modules, with no database. Task C5. **Built** in `app/core/request_id.py`, `errors.py` and `logging.py`, with tests in `tests/unit/`. The interfaces below are what they do; the notes under "Built in C5" are the points where the code made a choice.

**Request ID (`app/core/request_id.py`).**

- An incoming `X-Request-Id` is accepted only if it matches `^[A-Za-z0-9-]{1,64}$`. Otherwise a new one is created. This prevents log injection.
- The ID is returned in `X-Request-Id` on every response, errors included.
- It is held in a context variable, so logging and audit read it with `get_request_id()`.

**Errors (`app/core/errors.py`).**

- Errors are RFC 9457 problem details with the media type `application/problem+json` and the fields `type`, `title`, `status`, `code` and `request_id`. They never contain patient content.
- One registry maps each machine code to its status and title. Spec section 13 gives the first codes: `entry.not_found`, `packet.range_too_large`, `share.hash_mismatch`. The registry in `errors.py` now holds thirteen codes: those three, `idempotency.key_reused`, `auth.token_rejected`, `auth.user_unknown`, `auth.forbidden`, `auth.keys_unavailable` (503, decided by Sandesh on pull request 47), `request.invalid`, `request.rejected`, `route.not_found`, `route.method_not_allowed` and `server.error`. The statuses and titles are proposed, because the spec gives only the code names.
- Handlers raise `ApiError("entry.not_found")`. An unknown exception becomes a 500 with the code `server.error` and no detail.
- Request validation errors keep the field path and drop the submitted value, because FastAPI's default response echoes the input, which can be entry text.

**Logging (`app/core/logging.py`).**

- One JSON line per request, with fields from an allow-list: request ID, method, route template, status, duration and user ID. A helper `log_event(event, **fields)` rejects any field not on the list, so text cannot slip in by accident.
- Request and response bodies, query parameters and SQL parameters are never logged. For an exception only its class name and the request ID are logged, not its message.
- Test (task C5): a request carrying a known piece of entry text must not leave that text in any captured log line.

The app factory (task D6) installs the token verifier and these three modules in one place, so any of them can be replaced without touching handlers.

**Built in C5 (for Sumukha to confirm)**

- **Install order.** `install_error_handlers(app)`, then `app.add_middleware(...)` with `UnhandledErrorMiddleware`, `RequestLogMiddleware` and `RequestIdMiddleware`, in that order, so the request ID is the outermost. `tests/unit/http_test_app.py` shows it.
- **Problem details.** `type` is `urn:thoughtlog:error:<code>` (proposed). A validation error is `request.invalid` with an `errors` list of `loc` and `type` only: the value and the message are dropped, and a field name that is not a plain identifier, or the key of an unexpected field, shows as `*`.
- **Unexpected errors.** `UnhandledErrorMiddleware` makes a 500 `server.error` problem and does not raise the exception again, so the server prints no traceback (its message could hold entry text). Only the class name reaches the log line.
- **Request ID.** Kept in a context variable and in `request.state.request_id`.
- **User ID in the log.** A handler sets `request.state.user_id`; the log line includes it when present. Task D7 sets it.
- **Server access log.** `configure_logging()` switches off `uvicorn.access`, because it prints the path and query string. The app factory (D6) calls it. Until then `poe run` still prints that log.
- **New dev dependency:** `httpx`, which FastAPI's test client needs.

### Confirmation (task B3)

This section was merged into `main` as draft 1 on 8 December 2026, before Sumukha had confirmed it. The confirmation is still pending.

- [ ] Sumukha: the interfaces are clear enough to build the endpoints on. His three questions on pull request 20 were answered in the text above; he has not yet replied.
- [ ] Open point 4 (the 403 for an unknown user) is decided by Sandesh at the walkthrough, and the decision is written here.
