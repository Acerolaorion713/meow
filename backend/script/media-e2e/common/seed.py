from __future__ import annotations

import os
import re
import subprocess
import tempfile
from dataclasses import dataclass
from pathlib import Path

from common.config import E2eConfig, PgConfig


DB_IDENTITY = "meow_e2e"
DB_CONTENT = "meow_content_e2e"
DB_RECORD = "meow_record_e2e"
DB_STORAGE = "meow_storage_e2e"
ALL_DBS = (DB_IDENTITY, DB_CONTENT, DB_RECORD, DB_STORAGE)
IDENTIFIER_RE = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*$")


@dataclass(frozen=True)
class TutorialSeed:
    community_id: int
    tutorial_id: int


def recreate_databases(config: E2eConfig) -> None:
    print("==> Recreating Media e2e PostgreSQL databases")
    for database in ALL_DBS:
        _drop_database(config.pg, database)
    for database in ALL_DBS:
        _create_database(config.pg, database)
    initialize_schemas(config)


def initialize_schemas(config: E2eConfig) -> None:
    print("==> Applying Media e2e schemas")
    sql = config.backend_dir / "src/main/resources/sql"
    exec_file(config.pg, DB_IDENTITY, sql / "schema-identity.sql")
    exec_file(config.pg, DB_CONTENT, sql / "schema-content.sql")
    exec_file(config.pg, DB_CONTENT, sql / "schema-content-postgresql.sql")
    exec_file(config.pg, DB_RECORD, sql / "schema-record.sql")
    exec_file(config.pg, DB_STORAGE, sql / "schema-storage.sql")


def drop_databases(config: E2eConfig) -> None:
    print("==> Dropping Media e2e PostgreSQL databases")
    for database in ALL_DBS:
        _drop_database(config.pg, database)


def seed_tutorial(config: E2eConfig, author_user_id: int, unique: str) -> TutorialSeed:
    name = f"media_e2e_{unique}"
    sql = f"""
    INSERT INTO communities (name, slug, description, status, created_by)
    VALUES ('Media E2E {unique}', '{name}', 'Media e2e community', 'ACTIVE', {author_user_id})
    RETURNING id;
    """
    community_id = int(query_one(config.pg, DB_CONTENT, sql))
    exec_sql(
        config.pg,
        DB_CONTENT,
        f"""
    INSERT INTO community_members (community_id, user_id, role, status)
    VALUES ({community_id}, {author_user_id}, 'OWNER', 'ACTIVE');
    """,
    )
    sql = f"""
    INSERT INTO tutorials (community_id, author_user_id, title, summary, status, review_status)
    VALUES ({community_id}, {author_user_id}, 'Media E2E Tutorial {unique}', 'media e2e tutorial', 'PUBLISHED', 'PENDING_REVIEW')
    RETURNING id;
    """
    tutorial_id = int(query_one(config.pg, DB_CONTENT, sql))
    return TutorialSeed(community_id=community_id, tutorial_id=tutorial_id)


def promote_user_to_admin(config: E2eConfig, user_id: int) -> None:
    exec_sql(config.pg, DB_IDENTITY, f"UPDATE users SET role = 'ADMIN', updated_at = CURRENT_TIMESTAMP WHERE id = {user_id};")


def exec_sql(pg: PgConfig, database: str, sql: str) -> str:
    return _run_sql_text(pg, database, sql).stdout


def exec_file(pg: PgConfig, database: str, sql_file: Path) -> str:
    return _run_psql(pg, database, ["-f", str(sql_file)]).stdout


def query_one(pg: PgConfig, database: str, sql: str) -> str:
    output = _run_sql_text(pg, database, sql, ["-At"]).stdout
    values = [line.strip() for line in output.splitlines() if line.strip()]
    if not values:
        raise RuntimeError(f"SQL returned no rows: {sql}")
    return values[0]


def _run_sql_text(pg: PgConfig, database: str, sql: str, extra_args: list[str] | None = None) -> subprocess.CompletedProcess[str]:
    with tempfile.NamedTemporaryFile("w", encoding="utf-8", suffix=".sql", delete=False) as handle:
        handle.write(sql)
        handle.write("\n")
        path = Path(handle.name)
    try:
        return _run_psql(pg, database, (extra_args or []) + ["-f", str(path)])
    finally:
        try:
            path.unlink()
        except OSError:
            pass


def _run_psql(pg: PgConfig, database: str, extra_args: list[str]) -> subprocess.CompletedProcess[str]:
    env = os.environ.copy()
    env["PGPASSWORD"] = pg.password
    env["PGCLIENTENCODING"] = "UTF8"
    args = ["psql", "-h", pg.host, "-p", str(pg.port), "-U", pg.user, "-d", database, "-v", "ON_ERROR_STOP=1"] + extra_args
    result = subprocess.run(args, text=True, capture_output=True, env=env, encoding="utf-8", errors="replace")
    if result.returncode != 0:
        raise RuntimeError(result.stderr.strip() or result.stdout.strip() or f"psql exited with {result.returncode}")
    return result


def _drop_database(pg: PgConfig, database: str) -> None:
    db = _identifier(database)
    try:
        exec_sql(pg, "postgres", f"DROP DATABASE IF EXISTS {db} WITH (FORCE);")
    except RuntimeError:
        exec_sql(pg, "postgres", f"DROP DATABASE IF EXISTS {db};")


def _create_database(pg: PgConfig, database: str) -> None:
    db = _identifier(database)
    exec_sql(pg, "postgres", f"CREATE DATABASE {db};")


def _identifier(value: str) -> str:
    if not IDENTIFIER_RE.fullmatch(value):
        raise ValueError(f"Unsafe SQL identifier: {value!r}")
    return value
