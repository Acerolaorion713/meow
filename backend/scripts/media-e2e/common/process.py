from __future__ import annotations

import os
import signal
import socket
import subprocess
import time
from dataclasses import dataclass
from pathlib import Path

import requests

from common.config import E2eConfig, PgConfig
from common.credential_keys import (
    DEFAULT_CREDENTIAL_ISSUER,
    DEFAULT_CREDENTIAL_KID,
    DEFAULT_CREDENTIAL_PASSPHRASE,
    DEFAULT_MEDIA_INTERNAL_AUDIENCE,
    DEFAULT_MEDIA_INTERNAL_ISSUER,
    DEFAULT_MEDIA_INTERNAL_KID,
)
DEFAULT_JWT_ISSUER = "meow-server-e2e"
DEFAULT_JWT_SECRET = "TestSecretKeyForJwtNeedsAtLeast32Chars123456"
DEFAULT_STORAGE_TOKEN_SECRET = "TestStorageTokenSecretNeedsAtLeast32Chars123"


@dataclass
class ManagedProcess:
    process: subprocess.Popen[bytes]
    stdout_handle: object
    stderr_handle: object
    stdout_log: Path
    stderr_log: Path
    name: str

    def stop(self) -> None:
        if self.process.poll() is not None:
            self._close()
            return
        print(f"==> Stopping {self.name}")
        if os.name == "nt":
            subprocess.run(["taskkill", "/PID", str(self.process.pid), "/T", "/F"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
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
        self._close()

    def _close(self) -> None:
        for handle in (self.stdout_handle, self.stderr_handle):
            try:
                handle.close()
            except Exception:
                pass


def port_in_use(host: str, port: int) -> bool:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.settimeout(1)
        return sock.connect_ex((host, port)) == 0


def tail(path: Path, lines: int = 120) -> str:
    if not path.exists():
        return f"{path} does not exist"
    return "\n".join(path.read_text(encoding="utf-8", errors="replace").splitlines()[-lines:])


def run_build(config: E2eConfig) -> None:
    if config.skip_build:
        print("==> Skipping backend build")
        return
    command = [str(config.backend_dir / ("mvnw.cmd" if os.name == "nt" else "mvnw")), "-DskipTests", "package"]
    print("==> Building backend: " + " ".join(command))
    result = subprocess.run(command, cwd=config.backend_dir)
    if result.returncode != 0:
        raise RuntimeError(f"Backend build failed with exit code {result.returncode}")


def start_backend(config: E2eConfig, reports_dir: Path, extra_env: dict[str, str]) -> ManagedProcess:
    if port_in_use("localhost", config.server_port):
        raise RuntimeError(f"Backend port {config.server_port} is already in use")

    key_dir = config.backend_dir / "e2e/keys"
    private_key = key_dir / "credential-private-encrypted.pem"
    jwks = key_dir / "credential-jwks.json"
    media_private_key = key_dir / "media-internal-private.pem"
    media_jwks = key_dir / "media-internal-jwks.json"
    try:
        from common.credential_keys import ensure_credential_keys, ensure_media_internal_keys
    except ModuleNotFoundError as exc:
        if exc.name == "cryptography":
            raise RuntimeError(
                "Missing Python dependency 'cryptography'. Run: "
                "python -m pip install -r backend/scripts/e2e/requirements.txt"
            ) from exc
        raise
    ensure_credential_keys(private_key, jwks)
    ensure_media_internal_keys(media_private_key, media_jwks)

    reports_dir.mkdir(parents=True, exist_ok=True)
    stdout_log = reports_dir / "backend.out.log"
    stderr_log = reports_dir / "backend.err.log"
    stdout_handle = stdout_log.open("wb")
    stderr_handle = stderr_log.open("wb")

    env = os.environ.copy()
    env.update(_backend_env(config, config.pg, private_key, jwks, media_jwks))
    env.update(extra_env)

    command = [
        str(config.backend_dir / ("mvnw.cmd" if os.name == "nt" else "mvnw")),
        "spring-boot:run",
        f"-Dspring-boot.run.profiles={config.profile}",
    ]
    kwargs = {} if os.name == "nt" else {"preexec_fn": os.setsid}
    print("==> Starting backend: " + " ".join(command))
    process = subprocess.Popen(command, cwd=config.backend_dir, env=env, stdout=stdout_handle, stderr=stderr_handle, **kwargs)
    managed = ManagedProcess(process, stdout_handle, stderr_handle, stdout_log, stderr_log, "backend")
    (reports_dir / "backend.pid").write_text(str(process.pid), encoding="utf-8")

    ready_url = f"{config.backend_url}/v3/api-docs"
    deadline = time.monotonic() + config.timeout_seconds
    last_error = ""
    while time.monotonic() < deadline:
        if process.poll() is not None:
            break
        try:
            response = requests.get(ready_url, timeout=3)
            if response.status_code == 200:
                print(f"==> Backend ready: {ready_url}")
                return managed
            last_error = f"HTTP {response.status_code}"
        except requests.RequestException as exc:
            last_error = str(exc)
        time.sleep(1.5)

    print("==> Backend startup failed or timed out")
    if last_error:
        print(f"Last readiness error: {last_error}")
    print("=== backend.out.log tail ===")
    print(tail(stdout_log))
    print("=== backend.err.log tail ===")
    print(tail(stderr_log))
    managed.stop()
    raise RuntimeError("Backend did not become ready")


def _file_uri(path: Path) -> str:
    return path.resolve().as_uri()


def _backend_env(config: E2eConfig, pg: PgConfig, private_key: Path, jwks: Path, media_jwks: Path) -> dict[str, str]:
    return {
        "SPRING_PROFILES_ACTIVE": config.profile,
        "MEOW_E2E_SERVER_PORT": str(config.server_port),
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
        "MEOW_E2E_STORAGE_BASE_PATH": str((config.backend_dir / "target/media-e2e-storage").resolve()),
        "MEOW_E2E_STORAGE_TEMP_PATH": str((config.backend_dir / "target/media-e2e-temp").resolve()),
        "MEOW_E2E_JWT_ISSUER": DEFAULT_JWT_ISSUER,
        "MEOW_E2E_JWT_SECRET": DEFAULT_JWT_SECRET,
        "MEOW_E2E_STORAGE_TOKEN_SECRET": DEFAULT_STORAGE_TOKEN_SECRET,
        "MEOW_E2E_CREDENTIAL_ISSUER": DEFAULT_CREDENTIAL_ISSUER,
        "MEOW_E2E_CREDENTIAL_KEY_ID": DEFAULT_CREDENTIAL_KID,
        "MEOW_E2E_CREDENTIAL_PRIVATE_KEY_PEM": _file_uri(private_key),
        "MEOW_E2E_CREDENTIAL_PRIVATE_KEY_PASSPHRASE": DEFAULT_CREDENTIAL_PASSPHRASE,
        "MEOW_E2E_OSS_WRITE_TOKEN_ISSUER": DEFAULT_CREDENTIAL_ISSUER,
        "MEOW_E2E_OSS_WRITE_TOKEN_JWKS_URL": _file_uri(jwks),
        "MEOW_OSS_INTERNAL_TOKEN_ISSUER": DEFAULT_MEDIA_INTERNAL_ISSUER,
        "MEOW_OSS_INTERNAL_TOKEN_AUDIENCE": DEFAULT_MEDIA_INTERNAL_AUDIENCE,
        "MEOW_OSS_INTERNAL_TOKEN_JWKS_URL": _file_uri(media_jwks),
        "MEOW_OSS_INTERNAL_TOKEN_JWKS_CACHE_SECONDS": "5",
    }


def e2e_media_internal_key_paths(config: E2eConfig) -> tuple[Path, Path]:
    key_dir = config.backend_dir / "e2e/keys"
    return key_dir / "media-internal-private.pem", key_dir / "media-internal-jwks.json"


def e2e_media_internal_env() -> dict[str, str]:
    return {
        "MEOW_MEDIA_OSS_TOKEN_ISSUER": DEFAULT_MEDIA_INTERNAL_ISSUER,
        "MEOW_MEDIA_OSS_TOKEN_AUDIENCE": DEFAULT_MEDIA_INTERNAL_AUDIENCE,
        "MEOW_MEDIA_OSS_KEY_ID": DEFAULT_MEDIA_INTERNAL_KID,
        "MEOW_MEDIA_OSS_TOKEN_TTL_SECONDS": "300",
    }
