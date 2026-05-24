from __future__ import annotations

import argparse
import os
import shutil
import socket
import subprocess
import sys
from pathlib import Path

from e2e_db import PgConfig, drop_e2e_databases, exec_sql, initialize_schemas, recreate_e2e_databases


def load_runner_modules():
    try:
        from e2e_server import start_server
        from e2e_token import ensure_credential_keys
        from oss_e2e import OssE2eRunner
        from oss_integrity import OssIntegrityRunner
        from oss_persistence import OssPersistenceRunner
        from oss_stress import OssStressRunner
    except ModuleNotFoundError as exc:
        print("Missing Python dependency. Run: pip install -r scripts/e2e/requirements.txt", file=sys.stderr)
        print(f"Missing module: {exc.name}", file=sys.stderr)
        raise SystemExit(2) from exc
    return start_server, ensure_credential_keys, OssE2eRunner, OssStressRunner, OssIntegrityRunner, OssPersistenceRunner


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
        backend_dir / "src/main/resources/sql/schema-identity.sql",
        backend_dir / "src/main/resources/sql/schema-content.sql",
        backend_dir / "src/main/resources/sql/schema-content-postgresql.sql",
        backend_dir / "src/main/resources/sql/schema-record.sql",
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
    parser.add_argument("--include-integrity", action="store_true", help="Run DB/filesystem integrity checks after functional e2e and after stress.")
    parser.add_argument("--include-persistence", action="store_true", help="Run upload -> app restart -> verify persistence checks.")
    parser.add_argument("--pg-stop-command", default=None, help="Explicit PostgreSQL stop command for persistence restart testing.")
    parser.add_argument("--pg-start-command", default=None, help="Explicit PostgreSQL start command for persistence restart testing.")
    parser.add_argument("--persistence-only", action="store_true", help="Only run persistence seed/verify after resetting the environment.")
    return parser.parse_args()


def mask_command(command: str, pg: PgConfig) -> str:
    masked = command
    if pg.password:
        masked = masked.replace(pg.password, "******")
    return masked


def run_user_shell_command(command: str, pg: PgConfig) -> None:
    print(f"==> Running user-provided command: {mask_command(command, pg)}")
    result = subprocess.run(command, shell=True)
    if result.returncode != 0:
        raise RuntimeError(f"User-provided command failed with exit code {result.returncode}: {mask_command(command, pg)}")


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
    start_server, ensure_credential_keys, OssE2eRunner, OssStressRunner, OssIntegrityRunner, OssPersistenceRunner = load_runner_modules()
    clean_start(backend_dir)

    base_url = f"http://localhost:{args.server_port}"

    def start_e2e_server():
        return start_server(backend_dir=backend_dir, pg=pg, server_port=args.server_port, reports_dir=reports_dir)

    def run_integrity(stage: str) -> int:
        print(f"==> Running OSS integrity check ({stage})")
        return OssIntegrityRunner(backend_dir=backend_dir, pg=pg, stage=stage).run()

    def run_persistence_seed() -> int:
        print("==> Running OSS persistence seed")
        return OssPersistenceRunner(backend_dir=backend_dir, base_url=base_url, pg=pg).seed()

    def run_persistence_verify(stage: str) -> int:
        print(f"==> Running OSS persistence verify ({stage})")
        return OssPersistenceRunner(backend_dir=backend_dir, base_url=base_url, pg=pg).verify(stage)

    try:
        recreate_e2e_databases(pg)
        initialize_schemas(pg, backend_dir)

        print("==> Ensuring OSS e2e keys exist")
        ensure_credential_keys(
            backend_dir / "e2e/keys/credential-private-encrypted.pem",
            backend_dir / "e2e/keys/credential-jwks.json",
        )

        server = start_e2e_server()

        if not args.persistence_only:
            print("==> Running OSS functional e2e scenarios")
            e2e_code = OssE2eRunner(backend_dir=backend_dir, base_url=base_url, pg=pg).run()
            if e2e_code != 0:
                exit_code = e2e_code
                return exit_code

            if args.include_integrity:
                integrity_code = run_integrity("after-functional")
                if integrity_code != 0:
                    exit_code = integrity_code
                    return exit_code
        else:
            print("==> PersistenceOnly enabled; skipping functional e2e and stress")

        if args.include_persistence or args.persistence_only:
            seed_code = run_persistence_seed()
            if seed_code != 0:
                exit_code = seed_code
                return exit_code

            print("==> Restarting Spring Boot for persistence verification")
            if server is not None:
                server.stop()
                server = None
            server = start_e2e_server()
            verify_code = run_persistence_verify("after-app-restart")
            if verify_code != 0:
                exit_code = verify_code
                return exit_code

            if args.pg_stop_command and args.pg_start_command:
                print("==> Restarting PostgreSQL by explicit user-provided commands")
                if server is not None:
                    server.stop()
                    server = None
                run_user_shell_command(args.pg_stop_command, pg)
                run_user_shell_command(args.pg_start_command, pg)
                server = start_e2e_server()
                pg_verify_code = run_persistence_verify("after-postgres-restart")
                if pg_verify_code != 0:
                    exit_code = pg_verify_code
                    return exit_code
            elif args.pg_stop_command or args.pg_start_command:
                raise RuntimeError("Both --pg-stop-command and --pg-start-command must be provided to run PostgreSQL restart verification.")

        if args.persistence_only:
            exit_code = 0
        elif args.skip_stress:
            print("==> Skipping OSS stress scenarios")
            exit_code = 0
        else:
            stress_code = OssStressRunner(
                backend_dir=backend_dir,
                base_url=base_url,
                pg=pg,
                workload="all",
                concurrency=10,
                requests_per_worker=20,
                file_size_kb=64,
                multipart_file_size_mb=32,
                part_size_mb=1,
                duration_seconds=30,
            ).run()
            if stress_code != 0:
                exit_code = stress_code
                return exit_code
            if args.include_integrity:
                integrity_code = run_integrity("after-stress")
                if integrity_code != 0:
                    exit_code = integrity_code
                    return exit_code
            exit_code = 0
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
