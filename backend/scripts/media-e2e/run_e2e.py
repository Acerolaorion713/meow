from __future__ import annotations

import os
import shutil
import sys
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPT_DIR))

from common.config import build_config, parse_args
from common.media_process import cleanup_media_runtime, preflight_media_service, start_media_service
from common.process import run_build, start_backend
from common.process import tail
from common.seed import recreate_databases
from suites.fake_media_e2e import run_fake_media_e2e
from suites.fake_uds_e2e import run_fake_uds_e2e
from suites.real_media_e2e import run_real_media_e2e


def main() -> int:
    args = parse_args()
    config = build_config(args)
    reports_dir = config.backend_dir / "target/media-e2e-reports"
    backend_process = None
    media_process = None
    exit_code = 1

    print(f"==> Repository root: {config.repo_root}")
    print(f"==> Backend URL: {config.backend_url}")
    print(f"==> Mode: {config.mode}")

    try:
        if config.start_db:
            clean_runtime_dirs(config)

        if config.mode == "real-media" and config.start_media:
            preflight_media_service(config)

        if config.start_db:
            recreate_databases(config)

        if config.start_backend:
            run_build(config)
            backend_process = start_backend(config, reports_dir, backend_env_for_mode(config))

        if config.mode == "real-media" and config.start_media:
            media_process = start_media_service(config, reports_dir)

        if config.mode == "fake":
            run_fake_media_e2e(config)
        elif config.mode == "fake-uds":
            run_fake_uds_e2e(config)
        elif config.mode == "real-media":
            run_real_media_e2e(config)
        else:
            raise RuntimeError(f"Unsupported mode: {config.mode}")

        print("==> Media e2e PASS")
        exit_code = 0
        return exit_code
    except Exception as exc:
        print(f"==> Media e2e FAIL: {exc}")
        print_diagnostics(config, reports_dir)
        exit_code = 1
        return exit_code
    finally:
        if media_process is not None and not config.keep_media and not config.keep_env:
            media_process.stop()
        elif media_process is not None:
            print(f"==> media_service pid {media_process.process.pid} left running")
        if backend_process is not None and not config.keep_running and not config.keep_env:
            backend_process.stop()
        elif backend_process is not None:
            print(f"==> backend pid {backend_process.process.pid} left running")
        if config.mode == "real-media":
            cleanup_media_runtime(config)


def backend_env_for_mode(config) -> dict[str, str]:
    if config.mode == "fake":
        return {
            "MEOW_MEDIA_FAKE_ENABLED": "true",
            "MEOW_MEDIA_ENABLED": "false",
            "MEOW_MEDIA_SYNC_ENABLED": "false",
        }
    if config.mode == "fake-uds":
        socket_path = config.media_socket or config.backend_dir / "target/media-e2e/media.sock"
        return {
            "MEOW_MEDIA_FAKE_ENABLED": "false",
            "MEOW_MEDIA_ENABLED": "true",
            "MEOW_MEDIA_SYNC_ENABLED": "false",
            "MEOW_MEDIA_SOCKET_PATH": str(socket_path),
        }
    if config.mode == "real-media":
        if config.media_socket is None:
            raise RuntimeError("real-media mode requires --media-socket.")
        return {
            "MEOW_MEDIA_FAKE_ENABLED": "false",
            "MEOW_MEDIA_ENABLED": "true",
            "MEOW_MEDIA_SYNC_ENABLED": "true",
            "MEOW_MEDIA_SOCKET_PATH": str(config.media_socket),
        }
    return {}


def print_diagnostics(config, reports_dir) -> None:
    if config.mode != "real-media":
        return
    for name in ("backend.out.log", "backend.err.log", "media.out.log", "media.err.log"):
        path = reports_dir / name
        print(f"=== {name} tail ===")
        print(tail(path))


def clean_runtime_dirs(config) -> None:
    for relative in ("target/media-e2e-storage", "target/media-e2e-temp", "target/media-e2e-reports"):
        path = config.backend_dir / relative
        if path.exists():
            shutil.rmtree(path)
    if config.mode == "real-media" and config.start_media and not config.keep_env:
        if config.media_home.exists():
            shutil.rmtree(config.media_home)
        if config.media_socket is not None:
            try:
                config.media_socket.unlink()
            except FileNotFoundError:
                pass
            except OSError:
                pass
    (config.backend_dir / "target/media-e2e-reports").mkdir(parents=True, exist_ok=True)


if __name__ == "__main__":
    raise SystemExit(main())
