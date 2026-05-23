from __future__ import annotations

import subprocess
import sys
from pathlib import Path


def main() -> int:
    output = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().with_name("tiny.mp4")
    output.parent.mkdir(parents=True, exist_ok=True)
    command = [
        "ffmpeg",
        "-y",
        "-f",
        "lavfi",
        "-i",
        "testsrc=size=160x90:rate=1",
        "-t",
        "1",
        "-pix_fmt",
        "yuv420p",
        str(output),
    ]
    result = subprocess.run(command)
    if result.returncode != 0:
        print("ffmpeg failed; install ffmpeg or pass an existing --fixture-video", file=sys.stderr)
        return result.returncode
    print(output)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
