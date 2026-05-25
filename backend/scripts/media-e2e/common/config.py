from __future__ import annotations

import argparse
import os
import platform
from dataclasses import dataclass
from pathlib import Path
from urllib.parse import urlparse


@dataclass(frozen=True)
class PgConfig:
    host: str
    port: int
    user: str
    password: str


@dataclass(frozen=True)
class E2eConfig:
    repo_root: Path
    backend_dir: Path
    media_e2e_dir: Path
    mode: str
    platform: str
    backend_url: str
    server_port: int
    start_db: bool
    start_backend: bool
    skip_build: bool
    media_socket: Path | None
    start_media: bool
    media_command: str
    media_home: Path
    media_state_path: Path
    media_storage_backend: str
    keep_media: bool
    keep_env: bool
    media_start_timeout_seconds: int
    media_log_dir: Path | None
    fixture_video: Path | None
    fixture_subtitle: Path
    keep_running: bool
    verbose: bool
    timeout_seconds: int
    profile: str
    pg: PgConfig


def locate_repo_root() -> Path:
    current = Path.cwd().resolve()
    candidates = [current, current / "backend", Path(__file__).resolve().parents[4]]
    candidates.extend(current.parents)
    for candidate in candidates:
        if (candidate / "backend/pom.xml").exists():
            return candidate.resolve()
        if (candidate / "pom.xml").exists() and candidate.name == "backend":
            return candidate.parent.resolve()
    raise RuntimeError("Cannot locate repository root. Run from the repository root or backend/.")


def detect_platform(value: str) -> str:
    if value != "auto":
        return value
    return "windows" if os.name == "nt" else "linux"


def parse_port(backend_url: str) -> int:
    parsed = urlparse(backend_url)
    if parsed.port:
        return parsed.port
    return 443 if parsed.scheme == "https" else 80


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Run Media upload-to-workspace e2e scenarios.")
    parser.add_argument("--mode", choices=("fake-uds", "real-media"), required=True)
    parser.add_argument("--platform", choices=("auto", "windows", "linux"), default="auto")
    parser.add_argument("--backend-url", default="http://localhost:18080")
    parser.add_argument("--start-db", action="store_true", help="Recreate and initialize e2e PostgreSQL databases.")
    parser.add_argument("--start-backend", action="store_true", help="Start a Spring Boot backend process for this run.")
    parser.add_argument("--skip-build", action="store_true", help="Skip mvnw package before starting backend.")
    parser.add_argument("--media-socket", default=None)
    parser.add_argument("--start-media", action="store_true", help="Start a real Go media_service for real-media mode.")
    parser.add_argument("--media-command", default="go run ./cmd/media_service", help="Command used to start media_service from the media/ directory.")
    parser.add_argument("--media-home", default=None, help="MEOW_MEDIA_HOME for auto-started real media_service.")
    parser.add_argument("--media-state-path", default=None, help="MEOW_MEDIA_STATE_PATH for auto-started real media_service.")
    parser.add_argument("--media-storage-backend", default="oss", choices=("oss", "local"), help="MEOW_MEDIA_STORAGE_BACKEND for auto-started media_service.")
    parser.add_argument("--keep-media", action="store_true", help="Keep auto-started media_service running and preserve its media_home/socket.")
    parser.add_argument("--keep-env", action="store_true", help="Keep backend/media processes, storage, socket, logs, and runtime directories after the run.")
    parser.add_argument("--media-start-timeout-seconds", type=int, default=60)
    parser.add_argument("--media-log-dir", default=None)
    parser.add_argument("--fixture-video", default=None)
    parser.add_argument("--fixture-subtitle", default=None)
    parser.add_argument("--keep-running", action="store_true", help="Do not stop the backend process after the run.")
    parser.add_argument("--verbose", action="store_true")
    parser.add_argument("--timeout-seconds", type=int, default=180)
    parser.add_argument("--profile", default="e2e")
    parser.add_argument("--pg-host", default="localhost")
    parser.add_argument("--pg-port", type=int, default=5432)
    parser.add_argument("--pg-user", default="postgres")
    parser.add_argument("--pg-password", default="")
    return parser.parse_args()


def build_config(args: argparse.Namespace) -> E2eConfig:
    repo_root = locate_repo_root()
    backend_dir = repo_root / "backend"
    media_e2e_dir = backend_dir / "scripts/media-e2e"
    fixture_subtitle = Path(args.fixture_subtitle).resolve() if args.fixture_subtitle else media_e2e_dir / "fixtures/zh.srt"
    fixture_video = Path(args.fixture_video).resolve() if args.fixture_video else None
    default_media_home = backend_dir / "target/media-e2e/media-home"
    media_home = Path(args.media_home).resolve() if args.media_home else default_media_home.resolve()
    media_state_path = Path(args.media_state_path).resolve() if args.media_state_path else (media_home / "state/media.db").resolve()
    media_socket = Path(args.media_socket).resolve() if args.media_socket else None
    if args.mode == "real-media" and args.start_media and media_socket is None:
        media_socket = (backend_dir / "target/media-e2e/media.sock").resolve()
    selected_platform = detect_platform(args.platform)
    if args.mode in ("fake-uds", "real-media") and selected_platform == "windows":
        raise RuntimeError(f"{args.mode} requires Linux or WSL because it uses Unix Domain Socket media transport.")
    if args.start_media and args.mode != "real-media":
        raise RuntimeError("--start-media is only supported in real-media mode.")
    return E2eConfig(
        repo_root=repo_root,
        backend_dir=backend_dir,
        media_e2e_dir=media_e2e_dir,
        mode=args.mode,
        platform=selected_platform,
        backend_url=args.backend_url.rstrip("/"),
        server_port=parse_port(args.backend_url),
        start_db=args.start_db,
        start_backend=args.start_backend,
        skip_build=args.skip_build,
        media_socket=media_socket,
        start_media=args.start_media,
        media_command=args.media_command,
        media_home=media_home,
        media_state_path=media_state_path,
        media_storage_backend=args.media_storage_backend,
        keep_media=args.keep_media,
        keep_env=args.keep_env,
        media_start_timeout_seconds=args.media_start_timeout_seconds,
        media_log_dir=Path(args.media_log_dir).resolve() if args.media_log_dir else None,
        fixture_video=fixture_video,
        fixture_subtitle=fixture_subtitle,
        keep_running=args.keep_running,
        verbose=args.verbose,
        timeout_seconds=args.timeout_seconds,
        profile=args.profile,
        pg=PgConfig(args.pg_host, args.pg_port, args.pg_user, args.pg_password),
    )


def command_name(base: str, windows_suffix: str = ".cmd") -> str:
    return f"{base}{windows_suffix}" if platform.system().lower().startswith("windows") else base
