"""Checks that the test run can reach PostgreSQL."""

from sqlalchemy import Engine, text


def test_database_is_reachable(engine: Engine) -> None:
    with engine.connect() as connection:
        assert connection.execute(text("SELECT 1")).scalar_one() == 1
