from __future__ import annotations

import subprocess
import time
from pathlib import Path

FFMPEG_TIMEOUT_SECONDS = 120


def ensure_ffmpeg() -> None:
    print("[e2e] ffmpeg check: start", flush=True)
    started_at = time.monotonic()
    try:
        subprocess.run(["ffmpeg", "-version"], check=True, stdout=subprocess.DEVNULL, stderr=subprocess.PIPE, text=True, timeout=30)
    except subprocess.TimeoutExpired as exc:
        raise RuntimeError("ffmpeg -version timeout after 30s") from exc
    except subprocess.CalledProcessError as exc:
        stderr = (exc.stderr or "").strip()
        tail = "\n".join(stderr.splitlines()[-20:]) if stderr else "<no stderr>"
        raise RuntimeError(f"ffmpeg -version failed (exit={exc.returncode})\n{tail}") from exc
    elapsed = time.monotonic() - started_at
    print(f"[e2e] ffmpeg check: ok ({elapsed:.2f}s)", flush=True)


def generate_source_mp4(path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    print(f"[e2e] fixture video: generating -> {path}", flush=True)
    started_at = time.monotonic()
    subprocess.run(
        [
            "ffmpeg",
            "-y",
            "-f",
            "lavfi",
            "-i",
            "testsrc2=size=320x180:rate=30",
            "-f",
            "lavfi",
            "-i",
            "sine=frequency=1000:sample_rate=48000",
            "-t",
            "8",
            "-c:v",
            "libx264",
            "-pix_fmt",
            "yuv420p",
            "-c:a",
            "aac",
            str(path),
        ],
        check=True,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
        timeout=FFMPEG_TIMEOUT_SECONDS,
    )
    elapsed = time.monotonic() - started_at
    print(f"[e2e] fixture video: ready ({elapsed:.2f}s)", flush=True)


def generate_zh_srt(path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    print(f"[e2e] fixture subtitle: writing -> {path}", flush=True)
    path.write_text(
        """1
00:00:00,000 --> 00:00:02,000
你好，世界。

2
00:00:02,000 --> 00:00:04,000
这是一段 E2E 字幕。

""",
        encoding="utf-8",
    )
    print("[e2e] fixture subtitle: ready", flush=True)
