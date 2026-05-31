#!/usr/bin/env python3
from __future__ import annotations

import argparse
import os
import shutil
import socket
import sys
from pathlib import Path


def locate_backend() -> Path:
    cwd = Path.cwd().resolve()
    candidates = [cwd, cwd / "backend", Path(__file__).resolve().parents[2]]
    candidates.extend(cwd.parents)
    for candidate in candidates:
        if (candidate / "pom.xml").exists() and (candidate / "scripts/e2e").is_dir():
            return candidate.resolve()
    raise RuntimeError("Cannot locate backend directory. Run from backend/ or repository root.")


BACKEND_DIR = locate_backend()
sys.path.insert(0, str(BACKEND_DIR / "scripts/e2e"))
sys.path.insert(0, str(BACKEND_DIR / "scripts/community-e2e/suites"))

import e2e_db  # noqa: E402
from community_api_e2e import CommunityApiE2eRunner  # noqa: E402
from e2e_db import PgConfig  # noqa: E402
from e2e_server import start_server  # noqa: E402
from e2e_token import ensure_credential_keys  # noqa: E402


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Run Community API black-box e2e against a real Spring Boot server.")
    parser.add_argument("--pg-host", default="localhost")
    parser.add_argument("--pg-port", type=int, default=5432)
    parser.add_argument("--pg-user", default="postgres")
    parser.add_argument("--pg-password", default="")
    parser.add_argument("--backend-url", default=None)
    parser.add_argument("--server-port", type=int, default=18082)
    parser.add_argument("--start-db", action="store_true", help="Recreate dedicated e2e PostgreSQL databases and apply schemas.")
    parser.add_argument("--start-backend", action="store_true", help="Start a Spring Boot backend process for the suite.")
    parser.add_argument("--keep-env", action="store_true")
    parser.add_argument("--verbose", action="store_true")
    return parser.parse_args()


def is_port_in_use(host: str, port: int) -> bool:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.settimeout(1)
        return sock.connect_ex((host, port)) == 0


def check_prerequisites(pg: PgConfig, start_backend_flag: bool, server_port: int) -> None:
    missing = [command for command in ("java", "psql") if shutil.which(command) is None]
    if os.name == "nt":
        if not (BACKEND_DIR / "mvnw.cmd").exists():
            missing.append("mvnw.cmd")
    elif not (BACKEND_DIR / "mvnw").exists():
        missing.append("mvnw")
    if missing:
        raise RuntimeError("Missing community e2e prerequisites: " + ", ".join(missing))
    if start_backend_flag and is_port_in_use("localhost", server_port):
        raise RuntimeError(f"Server port {server_port} is already in use")
    try:
        e2e_db.exec_sql(pg, "postgres", "SELECT 1;")
    except RuntimeError as exc:
        raise RuntimeError(f"PostgreSQL connection failed. Check --pg-* options. psql error: {exc}") from exc


def clean_dirs() -> tuple[Path, Path]:
    reports_dir = BACKEND_DIR / "target/community-e2e-reports"
    logs_dir = BACKEND_DIR / "target/community-e2e-logs"
    for path in (
        reports_dir,
        logs_dir,
        BACKEND_DIR / "target/community-e2e-storage",
        BACKEND_DIR / "target/community-e2e-temp",
    ):
        if path.exists():
            shutil.rmtree(path)
        path.mkdir(parents=True, exist_ok=True)
    return reports_dir, logs_dir


def configure_backend_env() -> None:
    os.environ.setdefault("MEOW_MEDIA_ENABLED", "false")
    os.environ.setdefault("MEOW_BOOTSTRAP_ADMIN_ENABLED", "true")
    os.environ.setdefault("MEOW_BOOTSTRAP_ADMIN_USERNAME", "e2e-admin")
    os.environ.setdefault("MEOW_BOOTSTRAP_ADMIN_EMAIL", "e2e-admin@example.com")
    os.environ.setdefault("MEOW_BOOTSTRAP_ADMIN_NICKNAME", "E2E Admin")
    os.environ.setdefault("MEOW_BOOTSTRAP_ADMIN_PASSWORD", "e2e12345")
    os.environ["MEOW_E2E_STORAGE_BASE_PATH"] = str((BACKEND_DIR / "target/community-e2e-storage").resolve())
    os.environ["MEOW_E2E_STORAGE_TEMP_PATH"] = str((BACKEND_DIR / "target/community-e2e-temp").resolve())


def main() -> int:
    args = parse_args()
    os.chdir(BACKEND_DIR)
    pg = PgConfig(args.pg_host, args.pg_port, args.pg_user, args.pg_password)
    reports_dir, logs_dir = clean_dirs()
    server = None
    try:
        check_prerequisites(pg, args.start_backend, args.server_port)
        if args.start_db:
            e2e_db.recreate_e2e_databases(pg)
            e2e_db.initialize_schemas(pg, BACKEND_DIR)

        ensure_credential_keys(
            BACKEND_DIR / "e2e/keys/credential-private-encrypted.pem",
            BACKEND_DIR / "e2e/keys/credential-jwks.json",
        )

        configure_backend_env()
        if args.start_backend:
            server = start_server(backend_dir=BACKEND_DIR, pg=pg, server_port=args.server_port, reports_dir=logs_dir)
            base_url = f"http://localhost:{args.server_port}"
        else:
            base_url = args.backend_url
            if not base_url:
                raise RuntimeError("--backend-url is required when --start-backend is not set")

        runner = CommunityApiE2eRunner(
            backend_dir=BACKEND_DIR,
            base_url=base_url.rstrip("/"),
            pg=pg,
            db=e2e_db,
            reports_dir=reports_dir,
            verbose=args.verbose,
        )
        return runner.run()
    finally:
        if server is not None:
            server.stop()
        if not args.keep_env:
            for path in (BACKEND_DIR / "target/community-e2e-storage", BACKEND_DIR / "target/community-e2e-temp"):
                if path.exists():
                    shutil.rmtree(path)


if __name__ == "__main__":
    raise SystemExit(main())
