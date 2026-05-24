from __future__ import annotations

import time

from common.assertions import api_data, assert_equal, assert_no_raw_urls
from common.auth import login, register_and_login
from common.config import E2eConfig
from common.fixtures import load_subtitle, load_video_bytes, sha256_hex
from common.http_client import HttpClient
from common.seed import promote_user_to_admin, seed_tutorial


def run_fake_media_e2e(config: E2eConfig, *, verify_public_outputs: bool = False) -> None:
    run_media_upload_to_workspace_flow(config, verify_public_outputs=verify_public_outputs)


def run_media_upload_to_workspace_flow(config: E2eConfig, *, verify_public_outputs: bool) -> None:
    client = HttpClient(config.backend_url, verbose=config.verbose, timeout=30)
    unique = str(int(time.time() * 1000))

    print("==> Creating e2e users through Auth API")
    author = register_and_login(client, f"media_author_{unique}", "Media Author")
    admin_registered = register_and_login(client, f"media_admin_{unique}", "Media Admin")
    other = register_and_login(client, f"media_other_{unique}", "Media Other")
    promote_user_to_admin(config, admin_registered.id)
    admin = login(client, admin_registered.username, admin_registered.password)

    seed = seed_tutorial(config, author.id, unique)
    print(f"==> Seeded tutorial={seed.tutorial_id} community={seed.community_id}")

    print("==> Checking auth negative cases")
    workspace_invalid = client.get(
        f"/api/tutorials/{seed.tutorial_id}/workspace",
        token="invalid-token",
        expected=401,
    )
    assert_equal(workspace_invalid.get("code"), 401, "invalid Authorization must return 401")

    client.post(
        "/api/resources/upload-sessions",
        source_upload_request(seed.tutorial_id, b"other", sha256_hex(b"other")),
        token=other.access_token,
        expected=403,
    )

    print("==> Uploading raw source through Resource API + /file/**")
    video_bytes, video_name, video_content_type = load_video_bytes(config.fixture_video, real_media=config.mode == "real-media")
    video_sha = sha256_hex(video_bytes)
    source_session = api_data(
        client.post(
            "/api/resources/upload-sessions",
            source_upload_request(seed.tutorial_id, video_bytes, video_sha, file_name=video_name, content_type=video_content_type),
            token=author.access_token,
        )
    )
    video_id = int(source_session["ownerId"])
    client.put_bytes(source_session["uploadUrl"], video_bytes, source_session["writeToken"], video_content_type)
    completed_source = api_data(client.post(f"/api/resources/upload-sessions/{source_session['uploadSessionId']}/complete", token=author.access_token))
    assert_equal(completed_source["status"], "COMPLETED", "source upload session should complete")

    print("==> Uploading subtitle through Resource API + /file/**")
    subtitle_bytes, subtitle_name, subtitle_content_type = load_subtitle(config.fixture_subtitle)
    subtitle_sha = sha256_hex(subtitle_bytes)
    subtitle_session = api_data(
        client.post(
            "/api/resources/upload-sessions",
            subtitle_upload_request(video_id, subtitle_bytes, subtitle_sha, file_name=subtitle_name, content_type=subtitle_content_type),
            token=author.access_token,
        )
    )
    client.put_bytes(subtitle_session["uploadUrl"], subtitle_bytes, subtitle_session["writeToken"], subtitle_content_type)
    completed_subtitle = api_data(client.post(f"/api/resources/upload-sessions/{subtitle_session['uploadSessionId']}/complete", token=author.access_token))
    assert_equal(completed_subtitle["status"], "COMPLETED", "subtitle upload session should complete")

    print("==> Checking admin-only endpoints")
    client.post(f"/api/tutorials/{seed.tutorial_id}/review/approve", token=author.access_token, expected=403)

    print("==> Approving review and syncing media")
    approve = api_data(client.post(f"/api/tutorials/{seed.tutorial_id}/review/approve", token=admin.access_token))
    pipeline_id = approve["pipelineId"]
    assert pipeline_id, "approve response must include pipelineId"
    client.post(f"/api/media/pipelines/{pipeline_id}/sync", token=author.access_token, expected=403)
    sync = sync_pipeline_until_succeeded(client, config, pipeline_id, admin.access_token)
    assert_equal(sync["status"], "SUCCEEDED", "pipeline sync status")

    print("==> Verifying workspace playback DTO")
    workspace_payload = client.get(f"/api/tutorials/{seed.tutorial_id}/workspace")
    assert_no_raw_urls(workspace_payload)
    workspace = api_data(workspace_payload)
    video = workspace["video"]
    assert_equal(video["id"], video_id, "workspace video id")
    assert_equal(video["status"], "READY", "workspace video status")
    assert_equal(video["playbackUrl"], f"/file/public/videos/{video_id}/hls/master.m3u8", "workspace playbackUrl")
    assert_equal(video["posterUrl"], f"/file/public/videos/{video_id}/poster/cover.jpg", "workspace posterUrl")
    tracks = video["tracks"]
    assert tracks, "workspace should include completed subtitle tracks"
    assert_equal(tracks[0]["url"], f"/file/public/videos/{video_id}/subtitles/zh.vtt", "workspace subtitle vtt")

    if verify_public_outputs:
        print("==> Verifying public output objects are readable")
        client.raw_get(video["playbackUrl"], expected=200)
        client.raw_get(video["posterUrl"], expected=200)
        client.raw_get(tracks[0]["url"], expected=200)
    else:
        print("==> Skipping public output object GET: fake media registers DB outputs only")


def source_upload_request(
    tutorial_id: int,
    data: bytes,
    sha: str,
    *,
    file_name: str = "source.mp4",
    content_type: str = "video/mp4",
) -> dict:
    return {
        "resourceType": "VIDEO",
        "ownerType": "TUTORIAL",
        "ownerId": tutorial_id,
        "purpose": "upload_source_video",
        "fileName": file_name,
        "contentType": content_type,
        "sizeBytes": len(data),
        "sha256": sha,
        "metadata": {},
    }


def subtitle_upload_request(
    video_id: int,
    data: bytes,
    sha: str,
    *,
    file_name: str = "zh.srt",
    content_type: str = "application/x-subrip",
) -> dict:
    return {
        "resourceType": "SUBTITLE",
        "ownerType": "VIDEO",
        "ownerId": video_id,
        "purpose": "upload_subtitle",
        "fileName": file_name,
        "contentType": content_type,
        "sizeBytes": len(data),
        "sha256": sha,
        "metadata": {
            "language": "zh",
            "format": "srt",
            "label": "Chinese",
        },
    }


def sync_pipeline_until_succeeded(client: HttpClient, config: E2eConfig, pipeline_id: str, admin_token: str) -> dict:
    deadline = time.monotonic() + config.timeout_seconds
    last_sync = None
    while time.monotonic() < deadline:
        last_sync = api_data(client.post(f"/api/media/pipelines/{pipeline_id}/sync", token=admin_token))
        status = last_sync["status"]
        if status == "SUCCEEDED":
            return last_sync
        if status in ("FAILED", "CANCELED"):
            raise RuntimeError(f"pipeline reached terminal failure status={status}: {last_sync}")
        if config.mode != "real-media":
            break
        print(f"==> Pipeline {pipeline_id} is {status}; waiting before next sync")
        time.sleep(2)
    raise RuntimeError(f"pipeline did not reach SUCCEEDED before timeout; last_sync={last_sync}")
