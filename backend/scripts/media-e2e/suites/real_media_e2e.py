from __future__ import annotations

import shutil

from common.config import E2eConfig
from common.fixtures import generate_tiny_video
from common.media_process import wait_for_media_socket
from suites.upload_to_workspace_flow import run_media_upload_to_workspace_flow


def run_real_media_e2e(config: E2eConfig) -> None:
    if config.media_socket is None:
        raise RuntimeError("real-media mode requires --media-socket.")
    if not config.media_socket.exists():
        raise RuntimeError(f"media socket does not exist: {config.media_socket}")
    wait_for_media_socket(config.media_socket, 5)
    if config.fixture_video is None:
        raise RuntimeError("real-media mode requires --fixture-video with a real mp4 fixture.")
    if not config.fixture_video.exists():
        if shutil.which("ffmpeg") is None:
            raise RuntimeError(
                f"fixture video does not exist and ffmpeg is not available to generate it: {config.fixture_video}"
            )
        print(f"==> Generating fixture video with ffmpeg: {config.fixture_video}")
        generate_tiny_video(config.fixture_video)
    if not config.fixture_video.is_file() or config.fixture_video.stat().st_size <= 0:
        raise RuntimeError(f"fixture video is not a readable non-empty file: {config.fixture_video}")
    if config.media_storage_backend != "oss":
        raise RuntimeError("real-media acceptance requires --media-storage-backend oss.")
    run_media_upload_to_workspace_flow(config, verify_public_outputs=True)
