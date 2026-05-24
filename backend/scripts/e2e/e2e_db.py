from __future__ import annotations

import os
import re
import subprocess
import tempfile
from dataclasses import dataclass
from pathlib import Path


MAIN_DB = "meow_e2e"
CONTENT_DB = "meow_content_e2e"
RECORD_DB = "meow_record_e2e"
STORAGE_DB = "meow_storage_e2e"
_IDENTIFIER_RE = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*$")


@dataclass(frozen=True)
class PgConfig:
    host: str = "localhost"
    port: int = 5432
    user: str = "postgres"
    password: str = ""


def _check_identifier(identifier: str) -> str:
    if not _IDENTIFIER_RE.fullmatch(identifier):
        raise ValueError(f"Unsafe PostgreSQL identifier: {identifier!r}")
    return identifier


def _psql_base_args(config: PgConfig, database: str) -> list[str]:
    return [
        "psql",
        "-h",
        config.host,
        "-p",
        str(config.port),
        "-U",
        config.user,
        "-d",
        database,
        "-v",
        "ON_ERROR_STOP=1",
    ]


def run_psql(config: PgConfig, database: str, extra_args: list[str]) -> subprocess.CompletedProcess[str]:
    env = os.environ.copy()
    env["PGPASSWORD"] = config.password
    env["PGCLIENTENCODING"] = "UTF8"
    args = _psql_base_args(config, database) + extra_args
    result = subprocess.run(args, text=True, capture_output=True, env=env, encoding="utf-8", errors="replace")
    if result.returncode != 0:
        message = result.stderr.strip() or result.stdout.strip() or f"psql exited with {result.returncode}"
        raise RuntimeError(message)
    return result


def exec_sql(config: PgConfig, database: str, sql: str) -> str:
    return run_sql_text(config, database, sql).stdout


def exec_file(config: PgConfig, database: str, sql_file: Path) -> str:
    return run_psql(config, database, ["-f", str(sql_file)]).stdout


def query(config: PgConfig, database: str, sql: str, separator: str = "|") -> list[str]:
    output = run_sql_text(config, database, sql, ["-At", "-F", separator]).stdout
    return [line for line in output.splitlines() if line.strip()]


def run_sql_text(
    config: PgConfig,
    database: str,
    sql: str,
    extra_args: list[str] | None = None,
) -> subprocess.CompletedProcess[str]:
    with tempfile.NamedTemporaryFile("w", encoding="utf-8", suffix=".sql", delete=False) as handle:
        handle.write(sql)
        handle.write("\n")
        sql_path = Path(handle.name)
    try:
        return run_psql(config, database, (extra_args or []) + ["-f", str(sql_path)])
    finally:
        try:
            sql_path.unlink()
        except OSError:
            pass


def drop_database(config: PgConfig, database: str) -> None:
    db = _check_identifier(database)
    try:
        exec_sql(config, "postgres", f"DROP DATABASE IF EXISTS {db} WITH (FORCE);")
    except RuntimeError:
        exec_sql(config, "postgres", f"DROP DATABASE IF EXISTS {db};")


def create_database(config: PgConfig, database: str) -> None:
    db = _check_identifier(database)
    exec_sql(config, "postgres", f"CREATE DATABASE {db};")


def recreate_e2e_databases(config: PgConfig) -> None:
    print("==> Recreating e2e PostgreSQL databases")
    drop_database(config, MAIN_DB)
    drop_database(config, CONTENT_DB)
    drop_database(config, RECORD_DB)
    drop_database(config, STORAGE_DB)
    create_database(config, MAIN_DB)
    create_database(config, CONTENT_DB)
    create_database(config, RECORD_DB)
    create_database(config, STORAGE_DB)


def initialize_schemas(config: PgConfig, backend_dir: Path) -> None:
    print("==> Applying e2e schemas")
    exec_file(config, MAIN_DB, backend_dir / "src/main/resources/sql/schema-identity.sql")
    exec_file(config, CONTENT_DB, backend_dir / "src/main/resources/sql/schema-content.sql")
    exec_file(config, CONTENT_DB, backend_dir / "src/main/resources/sql/schema-content-postgresql.sql")
    exec_file(config, RECORD_DB, backend_dir / "src/main/resources/sql/schema-record.sql")
    exec_file(config, STORAGE_DB, backend_dir / "src/main/resources/sql/schema-storage.sql")


def drop_e2e_databases(config: PgConfig) -> None:
    print("==> Dropping e2e PostgreSQL databases")
    drop_database(config, MAIN_DB)
    drop_database(config, CONTENT_DB)
    drop_database(config, RECORD_DB)
    drop_database(config, STORAGE_DB)
