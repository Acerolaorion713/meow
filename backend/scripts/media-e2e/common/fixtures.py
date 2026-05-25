from __future__ import annotations

import hashlib
import subprocess
from pathlib import Path


def load_video_bytes(path: Path | None, *, real_media: bool) -> tuple[bytes, str, str]:
    if path is not None:
        data = path.read_bytes()
        return data, path.name, "video/mp4"
    if real_media:
        raise RuntimeError("real-media mode requires --fixture-video pointing at a real tiny mp4 file.")
    data = b"fake-media-e2e-video-bytes\n"
    return data, "source.mp4", "video/mp4"


def load_subtitle(path: Path) -> tuple[bytes, str, str]:
    data = path.read_bytes()
    return data, path.name, "application/x-subrip"


def sha256_hex(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def generate_tiny_video(output: Path) -> None:
    output.parent.mkdir(parents=True, exist_ok=True)
    command = [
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
        str(output),
    ]
    result = subprocess.run(command, text=True, capture_output=True)
    if result.returncode != 0:
        raise RuntimeError("ffmpeg failed to generate tiny video:\n" + (result.stderr or result.stdout))
