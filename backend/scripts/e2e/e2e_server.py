from __future__ import annotations

import os
import signal
import subprocess
import time
from dataclasses import dataclass
from pathlib import Path

import requests

from e2e_db import PgConfig
from e2e_token import (
    DEFAULT_CREDENTIAL_ISSUER,
    DEFAULT_CREDENTIAL_KID,
    DEFAULT_CREDENTIAL_PASSPHRASE,
    DEFAULT_JWT_ISSUER,
    DEFAULT_JWT_SECRET,
    DEFAULT_STORAGE_TOKEN_SECRET,
)


@dataclass
class E2eServer:
    process: subprocess.Popen[bytes]
    stdout_handle: object
    stderr_handle: object
    stdout_log: Path
    stderr_log: Path

    def stop(self) -> None:
        if self.process.poll() is not None:
            self._close_logs()
            return

        print("==> Stopping Spring Boot e2e server")
        if os.name == "nt":
            subprocess.run(
                ["taskkill", "/PID", str(self.process.pid), "/T", "/F"],
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
            )
        else:
            try:
                os.killpg(os.getpgid(self.process.pid), signal.SIGTERM)
                self.process.wait(timeout=10)
            except Exception:
                try:
                    os.killpg(os.getpgid(self.process.pid), signal.SIGKILL)
                except Exception:
                    self.process.kill()
        try:
            self.process.wait(timeout=10)
        except subprocess.TimeoutExpired:
            self.process.kill()
        self._close_logs()

    def _close_logs(self) -> None:
        for handle in (self.stdout_handle, self.stderr_handle):
            try:
                handle.close()
            except Exception:
                pass


def _tail(path: Path, lines: int = 120) -> str:
    if not path.exists():
        return f"{path} does not exist"
    data = path.read_text(encoding="utf-8", errors="replace").splitlines()
    return "\n".join(data[-lines:])


def _file_uri(path: Path) -> str:
    return path.resolve().as_uri()


def start_server(
    *,
    backend_dir: Path,
    pg: PgConfig,
    server_port: int,
    reports_dir: Path,
    timeout_seconds: int = 90,
) -> E2eServer:
    print(f"==> Starting Spring Boot e2e server on port {server_port}")
    reports_dir.mkdir(parents=True, exist_ok=True)
    stdout_log = reports_dir / "server.out.log"
    stderr_log = reports_dir / "server.err.log"
    stdout_handle = stdout_log.open("wb")
    stderr_handle = stderr_log.open("wb")

    private_key = backend_dir / "e2e/keys/credential-private-encrypted.pem"
    jwks = backend_dir / "e2e/keys/credential-jwks.json"
    env = os.environ.copy()
    env.update(
        {
            "SPRING_PROFILES_ACTIVE": "e2e",
            "MEOW_E2E_SERVER_PORT": str(server_port),
            "MEOW_E2E_DB_URL": f"jdbc:postgresql://{pg.host}:{pg.port}/meow_e2e",
            "MEOW_E2E_DB_USERNAME": pg.user,
            "MEOW_E2E_DB_PASSWORD": pg.password,
            "MEOW_E2E_CONTENT_DB_URL": f"jdbc:postgresql://{pg.host}:{pg.port}/meow_content_e2e",
            "MEOW_E2E_CONTENT_DB_USERNAME": pg.user,
            "MEOW_E2E_CONTENT_DB_PASSWORD": pg.password,
            "MEOW_E2E_RECORD_DB_URL": f"jdbc:postgresql://{pg.host}:{pg.port}/meow_record_e2e",
            "MEOW_E2E_RECORD_DB_USERNAME": pg.user,
            "MEOW_E2E_RECORD_DB_PASSWORD": pg.password,
            "MEOW_E2E_STORAGE_DB_URL": f"jdbc:postgresql://{pg.host}:{pg.port}/meow_storage_e2e",
            "MEOW_E2E_STORAGE_DB_USERNAME": pg.user,
            "MEOW_E2E_STORAGE_DB_PASSWORD": pg.password,
            "MEOW_E2E_STORAGE_BASE_PATH": str((backend_dir / "target/e2e-storage").resolve()),
            "MEOW_E2E_STORAGE_TEMP_PATH": str((backend_dir / "target/e2e-temp").resolve()),
            "MEOW_E2E_JWT_ISSUER": DEFAULT_JWT_ISSUER,
            "MEOW_E2E_JWT_SECRET": DEFAULT_JWT_SECRET,
            "MEOW_E2E_STORAGE_TOKEN_SECRET": DEFAULT_STORAGE_TOKEN_SECRET,
            "MEOW_E2E_CREDENTIAL_ISSUER": DEFAULT_CREDENTIAL_ISSUER,
            "MEOW_E2E_CREDENTIAL_KEY_ID": DEFAULT_CREDENTIAL_KID,
            "MEOW_E2E_CREDENTIAL_PRIVATE_KEY_PEM": _file_uri(private_key),
            "MEOW_E2E_CREDENTIAL_PRIVATE_KEY_PASSPHRASE": DEFAULT_CREDENTIAL_PASSPHRASE,
            "MEOW_E2E_OSS_WRITE_TOKEN_ISSUER": DEFAULT_CREDENTIAL_ISSUER,
            "MEOW_E2E_OSS_WRITE_TOKEN_JWKS_URL": _file_uri(jwks),
        }
    )

    if os.name == "nt":
        command = [str(backend_dir / "mvnw.cmd"), "spring-boot:run", "-Dspring-boot.run.profiles=e2e"]
        kwargs = {}
    else:
        command = [str(backend_dir / "mvnw"), "spring-boot:run", "-Dspring-boot.run.profiles=e2e"]
        kwargs = {"preexec_fn": os.setsid}

    process = subprocess.Popen(
        command,
        cwd=backend_dir,
        env=env,
        stdout=stdout_handle,
        stderr=stderr_handle,
        **kwargs,
    )
    server = E2eServer(process, stdout_handle, stderr_handle, stdout_log, stderr_log)
    (reports_dir / "server.pid").write_text(str(process.pid), encoding="utf-8")

    ready_url = f"http://localhost:{server_port}/v3/api-docs"
    deadline = time.monotonic() + timeout_seconds
    last_error = ""
    while time.monotonic() < deadline:
        if process.poll() is not None:
            break
        try:
            response = requests.get(ready_url, timeout=3)
            if response.status_code == 200:
                print(f"==> Server ready: {ready_url}")
                return server
            last_error = f"HTTP {response.status_code}"
        except requests.RequestException as exc:
            last_error = str(exc)
        time.sleep(1.5)

    print("==> Server startup failed or timed out")
    if last_error:
        print(f"Last readiness error: {last_error}")
    print("=== server.out.log tail ===")
    print(_tail(stdout_log))
    print("=== server.err.log tail ===")
    print(_tail(stderr_log))
    server.stop()
    raise RuntimeError("Spring Boot e2e server did not become ready")
