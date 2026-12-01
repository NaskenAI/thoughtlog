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

Test line for the CI path filter. Not to be merged.
