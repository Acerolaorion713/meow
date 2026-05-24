from __future__ import annotations

import argparse
import os
import random
import time
import traceback
from pathlib import Path

from e2e_environment import EnvironmentManager, PgArgs
from e2e_keys import make_user_jwt, make_write_token
from fixture_factory import ensure_ffmpeg, generate_source_mp4, generate_zh_srt
from media_rpc_client import MediaRpcClient
from oss_client import OssClient


FORBIDDEN_KEY_PARTS = [
    "_" * 2 + "e2e" + "_" * 2,
    "video" + "_" + "001",
    "/media/" + "v1/",
    "/" + "media" + "/",
]


def assert_safe_key(key: str, run_id: str) -> None:
    if run_id in key:
        raise RuntimeError(f"key must not contain run_id: {key}")
    for part in FORBIDDEN_KEY_PARTS:
        if part in key:
            raise RuntimeError(f"forbidden key part {part}: {key}")


def must_video_id() -> int:
    return random.randint(10_000_000, 2_000_000_000)


def expected_output_keys(video_id: int) -> list[str]:
    return [
        f"videos/{video_id}/hls/master.m3u8",
        f"videos/{video_id}/hls/segment_000001.ts",
        f"videos/{video_id}/poster/cover.jpg",
        f"videos/{video_id}/frames/frame_000001.jpg",
        f"videos/{video_id}/subtitles/zh.vtt",
    ]


def run_success_case(env, oss: OssClient, rpc: MediaRpcClient, timeout_seconds: int) -> None:
    print("[e2e] scenario=start success", flush=True)
    video_id = must_video_id()
    if not isinstance(video_id, int):
        raise RuntimeError("video_id must be int")

    src_key = f"videos/{video_id}/raw/source.mp4"
    sub_key = f"videos/{video_id}/raw/subtitles/zh.srt"
    out_prefix = f"videos/{video_id}/"
    for k in [src_key, sub_key, out_prefix]:
        assert_safe_key(k, env.run_id)
    if out_prefix != f"videos/{video_id}/":
        raise RuntimeError("output prefix mismatch")

    fixtures = env.tmp_root / "fixtures"
    source_path = fixtures / "source.mp4"
    subtitle_path = fixtures / "zh.srt"
    generate_source_mp4(source_path)
    generate_zh_srt(subtitle_path)
    print(f"[e2e] fixtures ready: video_id={video_id}", flush=True)

    oss.put_file("private", src_key, source_path)
    oss.put_file("private", sub_key, subtitle_path)
    print(f"[e2e] uploaded source+subtitle: video_id={video_id}", flush=True)

    pipeline_id = f"pipeline-{env.run_id}-success"
    rpc.submit_pipeline(
        pipeline_id=pipeline_id,
        video_id=video_id,
        source_bucket="private",
        source_key=src_key,
        output_bucket="public",
        output_prefix=out_prefix,
        with_subtitle=True,
    )
    result = rpc.wait_terminal(pipeline_id, timeout_seconds)
    if result.status != "PIPELINE_STATUS_SUCCEEDED":
        events = rpc.list_pipeline_events(pipeline_id)
        raise RuntimeError(f"success case failed status={result.status} error={result.error_message} events={events}")

    master = oss.get_public_object("public", f"videos/{video_id}/hls/master.m3u8").decode("utf-8", errors="replace")
    if "segment_000001.ts" not in master:
        raise RuntimeError("master.m3u8 does not reference segment_000001.ts")

    vtt = oss.get_public_object("public", f"videos/{video_id}/subtitles/zh.vtt").decode("utf-8", errors="replace")
    if not vtt.startswith("WEBVTT"):
        raise RuntimeError("zh.vtt does not start with WEBVTT")

    for key in expected_output_keys(video_id):
        size = oss.head_public_object("public", key)
        if size <= 0:
            raise RuntimeError(f"output empty: {key}")
    print(f"[e2e] scenario=done success video_id={video_id}", flush=True)


def run_missing_source_case(env, oss: OssClient, rpc: MediaRpcClient, timeout_seconds: int) -> list[str]:
    print("[e2e] scenario=start missing-source", flush=True)
    video_id = must_video_id()
    src_key = f"videos/{video_id}/raw/source.mp4"
    out_prefix = f"videos/{video_id}/"
    for k in [src_key, out_prefix]:
        assert_safe_key(k, env.run_id)

    pipeline_id = f"pipeline-{env.run_id}-missing-source"
    rpc.submit_pipeline(
        pipeline_id=pipeline_id,
        video_id=video_id,
        source_bucket="private",
        source_key=src_key,
        output_bucket="public",
        output_prefix=out_prefix,
        with_subtitle=False,
    )
    result = rpc.wait_terminal(pipeline_id, timeout_seconds)
    if result.status != "PIPELINE_STATUS_FAILED":
        raise RuntimeError(f"missing source case should fail, got {result.status}")
    events = rpc.list_pipeline_events(pipeline_id)

    should_not_exist = [
        f"videos/{video_id}/hls/master.m3u8",
        f"videos/{video_id}/poster/cover.jpg",
        f"videos/{video_id}/frames/frame_000001.jpg",
    ]
    if oss.list_like_prefix_exists("public", should_not_exist):
        raise RuntimeError("public outputs should not exist for missing source case")
    print(f"[e2e] scenario=done missing-source video_id={video_id}", flush=True)
    return events


def run_public_write_auth_negative_case(env, oss: OssClient, user_jwt: str) -> None:
    print("[e2e] scenario=start auth-negative", flush=True)
    fixtures = env.tmp_root / "fixtures"
    source_path = fixtures / "source.mp4"
    generate_source_mp4(source_path)

    video_id = must_video_id()
    key = f"videos/{video_id}/raw/header-check.mp4"
    write_token = make_write_token(
        private_key_path=env.credential_key.private_key_path,
        passphrase=env.credential_passphrase,
        issuer="meow-credential-e2e",
        kid="e2e-credential-key-1",
        bucket="private",
        key=key,
        action="oss:PutObject",
    )

    x_write_resp = oss.put_file_with_headers(
        bucket="private",
        key=key,
        path=source_path,
        headers={"X-Write-Token": write_token, "Content-Type": "application/octet-stream"},
    )
    if x_write_resp.status_code != 401:
        raise RuntimeError(f"X-Write-Token should be rejected: status={x_write_resp.status_code}")

    user_jwt_resp = oss.put_file_with_headers(
        bucket="private",
        key=key,
        path=source_path,
        headers={"Authorization": f"Bearer {user_jwt}", "Content-Type": "application/octet-stream"},
    )
    if user_jwt_resp.status_code != 401:
        raise RuntimeError(f"user jwt should be rejected for /file write: status={user_jwt_resp.status_code}")
    print("[e2e] scenario=done auth-negative", flush=True)


def parse_args() -> argparse.Namespace:
    p = argparse.ArgumentParser(description="Media-OSS E2E")
    p.add_argument("--pg-host", required=True)
    p.add_argument("--pg-port", type=int, required=True)
    p.add_argument("--pg-user", required=True)
    p.add_argument("--pg-password", required=True)
    p.add_argument("--backend-port", type=int, default=18080)
    p.add_argument("--timeout-seconds", type=int, default=300)
    return p.parse_args()


def main() -> int:
    print("[e2e] bootstrap: script entry", flush=True)
    boot_started_at = time.monotonic()
    args = parse_args()
    print(
        f"[e2e] args: pg_host={args.pg_host} pg_port={args.pg_port} pg_user={args.pg_user} backend_port={args.backend_port} timeout_seconds={args.timeout_seconds}",
        flush=True,
    )
    repo_root = Path(__file__).resolve().parents[2]
    print(f"[e2e] repo_root={repo_root}", flush=True)
    keep_env = os.getenv("MEOW_MEDIA_E2E_KEEP_ENV") == "1"
    print(f"[e2e] keep_env={keep_env}", flush=True)
    print("[e2e] bootstrap: checking dependencies", flush=True)
    ensure_ffmpeg()
    print("[e2e] bootstrap: creating runtime env", flush=True)

    mgr = EnvironmentManager(
        repo_root=repo_root,
        pg=PgArgs(host=args.pg_host, port=args.pg_port, user=args.pg_user, password=args.pg_password),
        backend_port=args.backend_port,
    )
    env = mgr.create()
    print(
        f"[e2e] created runtime: run_id={env.run_id} tmp_root={env.tmp_root} (bootstrap {time.monotonic() - boot_started_at:.2f}s)",
        flush=True,
    )

    pipeline_events: list[str] = []
    try:
        print("[e2e] prepare databases", flush=True)
        mgr.prepare_databases(env)
        print("[e2e] start backend", flush=True)
        mgr.start_backend(env)

        user_jwt = make_user_jwt(secret="TestSecretKeyForJwtNeedsAtLeast32Chars123456", issuer="meow-server-e2e")
        oss = OssClient(
            endpoint=f"http://127.0.0.1:{env.backend_port}",
            user_jwt=user_jwt,
            write_token_factory=lambda bucket, key, action: make_write_token(
                private_key_path=env.credential_key.private_key_path,
                passphrase=env.credential_passphrase,
                issuer="meow-credential-e2e",
                kid="e2e-credential-key-1",
                bucket=bucket,
                key=key,
                action=action,
            ),
        )

        print("[e2e] start media", flush=True)
        mgr.start_media(env)
        rpc = MediaRpcClient(env.media_socket_path)

        run_public_write_auth_negative_case(env, oss, user_jwt)
        run_success_case(env, oss, rpc, args.timeout_seconds)
        pipeline_events = run_missing_source_case(env, oss, rpc, args.timeout_seconds)

        print("[PASS] Media-OSS E2E succeeded")
        return 0
    except Exception:
        print("[FAIL] Media-OSS E2E failed")
        print(f"tmp_root={env.tmp_root}")
        print(f"backend_stdout={env.backend_stdout}")
        print(f"backend_stderr={env.backend_stderr}")
        print(f"media_stdout={env.media_stdout}")
        print(f"media_stderr={env.media_stderr}")
        print(f"db_main={env.main_db}")
        print(f"db_storage={env.storage_db}")
        print("=== backend.out tail ===")
        print(mgr.tail_log(env.backend_stdout))
        print("=== backend.err tail ===")
        print(mgr.tail_log(env.backend_stderr))
        print("=== media.out tail ===")
        print(mgr.tail_log(env.media_stdout))
        print("=== media.err tail ===")
        print(mgr.tail_log(env.media_stderr))
        if pipeline_events:
            print("pipeline_events:")
            for line in pipeline_events[:40]:
                print(line)
        traceback.print_exc()
        return 1
    finally:
        print(f"[e2e] cleanup keep_env={keep_env}", flush=True)
        mgr.cleanup(env, keep_env=keep_env)
        if keep_env:
            print(f"[KEEP_ENV] preserved: {env.tmp_root}")


if __name__ == "__main__":
    raise SystemExit(main())
