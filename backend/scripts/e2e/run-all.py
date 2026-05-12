from __future__ import annotations

import argparse
import os
import shutil
import socket
import sys
from pathlib import Path

from e2e_db import PgConfig, drop_e2e_databases, exec_sql, initialize_schemas, recreate_e2e_databases


def load_runner_modules():
    try:
        from e2e_server import start_server
        from e2e_token import ensure_oss_keys
        from oss_e2e import OssE2eRunner
        from oss_stress import OssStressRunner
    except ModuleNotFoundError as exc:
        print("Missing Python dependency. Run: pip install -r scripts/e2e/requirements.txt", file=sys.stderr)
        print(f"Missing module: {exc.name}", file=sys.stderr)
        raise SystemExit(2) from exc
    return start_server, ensure_oss_keys, OssE2eRunner, OssStressRunner


def locate_backend() -> Path:
    cwd = Path.cwd().resolve()
    candidates = [cwd, cwd / "backend", Path(__file__).resolve().parents[2]]
    candidates.extend(cwd.parents)
    for candidate in candidates:
        if (candidate / "pom.xml").exists() and (candidate / "scripts/e2e").is_dir():
            return candidate.resolve()
    raise RuntimeError("Cannot locate backend directory. Run from backend/ or repository root.")


def command_exists(command: str) -> bool:
    return shutil.which(command) is not None


def check_env(backend_dir: Path, server_port: int, pg: PgConfig) -> None:
    print("==> Checking e2e prerequisites")
    missing: list[str] = []
    for command in ("java", "javac", "psql"):
        if not command_exists(command):
            missing.append(command)

    if not sys.executable:
        missing.append("python")
    elif not command_exists("python") and not command_exists("python3"):
        missing.append("python")

    if os.name == "nt":
        if not (backend_dir / "mvnw.cmd").exists():
            missing.append("mvnw.cmd")
    else:
        mvnw = backend_dir / "mvnw"
        if not mvnw.exists():
            missing.append("mvnw")
        elif not os.access(mvnw, os.X_OK):
            missing.append("mvnw executable permission; run: chmod +x mvnw scripts/e2e/run-all.sh")

    required_files = [
        backend_dir / "src/main/resources/sql/schema.sql",
        backend_dir / "src/main/resources/sql/schema-storage.sql",
    ]
    for path in required_files:
        if not path.exists():
            missing.append(str(path.relative_to(backend_dir)))

    if missing:
        raise RuntimeError("Missing e2e prerequisites: " + ", ".join(missing))

    if is_port_in_use("localhost", server_port):
        raise RuntimeError(f"Server port {server_port} is already in use")

    try:
        exec_sql(pg, "postgres", "SELECT 1;")
    except RuntimeError as exc:
        raise RuntimeError(
            "PostgreSQL connection failed. Check --pg-host, --pg-port, --pg-user, and --pg-password. "
            f"psql error: {exc}"
        ) from exc
    print("==> PostgreSQL connection OK")


def is_port_in_use(host: str, port: int) -> bool:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.settimeout(1)
        return sock.connect_ex((host, port)) == 0


def remove_dir(path: Path) -> None:
    if path.exists():
        shutil.rmtree(path)


def clean_start(backend_dir: Path) -> None:
    print("==> Cleaning e2e filesystem")
    for relative in ("target/e2e-storage", "target/e2e-temp", "target/e2e-downloads", "target/e2e-reports"):
        remove_dir(backend_dir / relative)
    (backend_dir / "target/e2e-reports").mkdir(parents=True, exist_ok=True)


def clean_runtime_files(backend_dir: Path) -> None:
    print("==> Cleaning e2e runtime files")
    for relative in ("target/e2e-storage", "target/e2e-temp", "target/e2e-downloads"):
        remove_dir(backend_dir / relative)


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Run OSS e2e against a real Spring Boot server.")
    parser.add_argument("--pg-host", default="localhost")
    parser.add_argument("--pg-port", type=int, default=5432)
    parser.add_argument("--pg-user", default="postgres")
    parser.add_argument("--pg-password", default="")
    parser.add_argument("--server-port", type=int, default=18080)
    parser.add_argument("--skip-stress", action="store_true")
    parser.add_argument("--keep-env", action="store_true")
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    backend_dir = locate_backend()
    os.chdir(backend_dir)
    pg = PgConfig(args.pg_host, args.pg_port, args.pg_user, args.pg_password)
    reports_dir = backend_dir / "target/e2e-reports"
    server = None
    exit_code = 1

    print(f"==> Backend directory: {backend_dir}")
    check_env(backend_dir, args.server_port, pg)
    start_server, ensure_oss_keys, OssE2eRunner, OssStressRunner = load_runner_modules()
    clean_start(backend_dir)

    try:
        recreate_e2e_databases(pg)
        initialize_schemas(pg, backend_dir)

        print("==> Ensuring OSS e2e keys exist")
        ensure_oss_keys(backend_dir / "e2e/keys/oss-private.pem", backend_dir / "e2e/keys/oss-jwks.json")

        server = start_server(backend_dir=backend_dir, pg=pg, server_port=args.server_port, reports_dir=reports_dir)

        print("==> Running OSS functional e2e scenarios")
        e2e_code = OssE2eRunner(
            backend_dir=backend_dir,
            base_url=f"http://localhost:{args.server_port}",
            pg=pg,
        ).run()
        if e2e_code != 0:
            exit_code = e2e_code
        elif args.skip_stress:
            print("==> Skipping OSS stress scenarios")
            exit_code = 0
        else:
            stress_code = OssStressRunner(
                backend_dir=backend_dir,
                base_url=f"http://localhost:{args.server_port}",
                pg=pg,
                workload="all",
                concurrency=10,
                requests_per_worker=20,
                file_size_kb=64,
                multipart_file_size_mb=32,
                part_size_mb=1,
                duration_seconds=30,
            ).run()
            exit_code = stress_code
    finally:
        active_exception = sys.exc_info()[0] is not None
        if server is not None:
            server.stop()
        if args.keep_env:
            print("==> KeepEnv enabled; e2e DB/files/logs preserved")
        else:
            try:
                drop_e2e_databases(pg)
            except Exception as exc:
                print(f"WARNING: failed to drop e2e databases during cleanup: {exc}")
                if not active_exception and exit_code == 0:
                    exit_code = 1
            try:
                clean_runtime_files(backend_dir)
            except Exception as exc:
                print(f"WARNING: failed to clean e2e runtime files: {exc}")
                if not active_exception and exit_code == 0:
                    exit_code = 1
    return exit_code


if __name__ == "__main__":
    raise SystemExit(main())
