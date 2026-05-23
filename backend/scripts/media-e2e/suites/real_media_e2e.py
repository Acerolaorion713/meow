from __future__ import annotations

from common.config import E2eConfig
from suites.fake_media_e2e import run_media_upload_to_workspace_flow


def run_real_media_e2e(config: E2eConfig) -> None:
    if config.media_socket is None:
        raise RuntimeError("real-media mode requires --media-socket.")
    if not config.media_socket.exists():
        raise RuntimeError(f"media socket does not exist: {config.media_socket}")
    if config.fixture_video is None:
        raise RuntimeError("real-media mode requires --fixture-video with a real mp4 fixture.")
    run_media_upload_to_workspace_flow(config, verify_public_outputs=True)
