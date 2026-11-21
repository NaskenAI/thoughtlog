"""Shared set-up for integration tests.

The database address comes from the DATABASE_URL environment variable, so
the same tests run against a native PostgreSQL, the local stack or the CI
database. Integration tests are skipped when it is not set.
"""

import os
from collections.abc import Iterator

import pytest
from sqlalchemy import Engine, create_engine


@pytest.fixture(scope="session")
def engine() -> Iterator[Engine]:
    url = os.environ.get("DATABASE_URL")
    if not url:
        pytest.skip("DATABASE_URL is not set")
    engine = create_engine(url)
    yield engine
    engine.dispose()
