from __future__ import annotations

import os
import shlex
import shutil
import socket
import subprocess
import time
from pathlib import Path

from common.config import E2eConfig
from common.credential_keys import ensure_media_internal_keys
from common.process import ManagedProcess, e2e_media_internal_env, e2e_media_internal_key_paths, tail


def start_media_service(config: E2eConfig, reports_dir: Path) -> ManagedProcess:
    preflight_media_service(config)
    assert config.media_socket is not None
    media_dir = config.repo_root / "media"
    _prepare_socket(config.media_socket)
    config.media_home.mkdir(parents=True, exist_ok=True)
    config.media_state_path.parent.mkdir(parents=True, exist_ok=True)
    reports_dir.mkdir(parents=True, exist_ok=True)

    media_private_key, media_jwks = e2e_media_internal_key_paths(config)
    ensure_media_internal_keys(media_private_key, media_jwks)

    stdout_log = (config.media_log_dir or reports_dir) / "media.out.log"
    stderr_log = (config.media_log_dir or reports_dir) / "media.err.log"
    stdout_log.parent.mkdir(parents=True, exist_ok=True)
    stdout_handle = stdout_log.open("wb")
    stderr_handle = stderr_log.open("wb")

    env = os.environ.copy()
    env.update(
        {
            "MEOW_MEDIA_HOME": str(config.media_home),
            "MEOW_MEDIA_SOCKET_PATH": str(config.media_socket),
            "MEOW_MEDIA_STATE_PATH": str(config.media_state_path),
            "MEOW_MEDIA_STORAGE_BACKEND": config.media_storage_backend,
            "MEOW_MEDIA_OSS_ENDPOINT": config.backend_url,
            "MEOW_MEDIA_OSS_INTERNAL_BASE_URL": f"{config.backend_url}/internal/file",
            "MEOW_MEDIA_OSS_PRIVATE_KEY_FILE": str(media_private_key.resolve()),
            "MEOW_MEDIA_MAX_RUNNING_PIPELINES": "1",
            "MEOW_MEDIA_MAX_FFMPEG_PROCESSES": "1",
        }
    )
    env.update(e2e_media_internal_env())

    command = shlex.split(config.media_command)
    print("==> Starting media_service: " + " ".join(command))
    kwargs = {} if os.name == "nt" else {"preexec_fn": os.setsid}
    process = subprocess.Popen(command, cwd=media_dir, env=env, stdout=stdout_handle, stderr=stderr_handle, **kwargs)
    managed = ManagedProcess(process, stdout_handle, stderr_handle, stdout_log, stderr_log, "media_service")
    (reports_dir / "media.pid").write_text(str(process.pid), encoding="utf-8")

    try:
        wait_for_media_socket(config.media_socket, config.media_start_timeout_seconds, managed)
    except Exception:
        managed.stop()
        raise
    return managed


def preflight_media_service(config: E2eConfig) -> None:
    if config.media_socket is None:
        raise RuntimeError("real-media --start-media requires --media-socket or the default media socket path.")
    media_dir = config.repo_root / "media"
    if not media_dir.exists():
        raise RuntimeError(f"media directory does not exist: {media_dir}")
    command = shlex.split(config.media_command or "")
    if not command:
        raise RuntimeError("--media-command must not be empty")
    if shutil.which("go") is None and command[:1] == ["go"]:
        raise RuntimeError("go executable was not found. Install Go toolchain before using real-media --start-media.")
    if config.media_storage_backend != "oss":
        print("==> WARNING: media storage backend is not oss; this run cannot be treated as real-media OSS acceptance.")


def wait_for_media_socket(socket_path: Path, timeout_seconds: int, process: ManagedProcess | None = None) -> None:
    deadline = time.monotonic() + timeout_seconds
    last_error = ""
    while time.monotonic() < deadline:
        if process is not None and process.process.poll() is not None:
            _print_media_logs(process)
            raise RuntimeError(f"media_service exited before socket became ready: {socket_path}")
        if socket_path.exists():
            try:
                with socket.socket(socket.AF_UNIX, socket.SOCK_STREAM) as sock:
                    sock.settimeout(1)
                    sock.connect(str(socket_path))
                print(f"==> media.sock ready: {socket_path}")
                return
            except OSError as exc:
                last_error = str(exc)
        time.sleep(0.2)
    if process is not None:
        _print_media_logs(process)
    detail = f" last_error={last_error}" if last_error else ""
    raise RuntimeError(f"media socket did not become connectable within {timeout_seconds}s: {socket_path}{detail}")


def cleanup_media_runtime(config: E2eConfig) -> None:
    if config.keep_env or config.keep_media:
        flag = "--keep-env" if config.keep_env else "--keep-media"
        print(f"==> {flag} set; preserving media runtime: {config.media_home}")
        return
    if not config.start_media:
        return
    shutil.rmtree(config.media_home, ignore_errors=True)
    if config.media_socket is not None:
        try:
            config.media_socket.unlink()
        except FileNotFoundError:
            pass
        except OSError:
            pass


def _prepare_socket(socket_path: Path) -> None:
    socket_path.parent.mkdir(parents=True, exist_ok=True)
    if not socket_path.exists():
        return
    try:
        with socket.socket(socket.AF_UNIX, socket.SOCK_STREAM) as sock:
            sock.settimeout(1)
            sock.connect(str(socket_path))
        raise RuntimeError(f"media socket is already in use: {socket_path}")
    except ConnectionRefusedError:
        socket_path.unlink()
    except OSError:
        socket_path.unlink()


def _print_media_logs(process: ManagedProcess) -> None:
    print("=== media.out.log tail ===")
    print(tail(process.stdout_log))
    print("=== media.err.log tail ===")
    print(tail(process.stderr_log))
