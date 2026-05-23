from __future__ import annotations

import time
from typing import Callable


def wait_until(label: str, timeout_seconds: int, interval_seconds: float, probe: Callable[[], bool]) -> None:
    deadline = time.monotonic() + timeout_seconds
    last_error: Exception | None = None
    while time.monotonic() < deadline:
        try:
            if probe():
                return
        except Exception as exc:
            last_error = exc
        time.sleep(interval_seconds)
    detail = f": {last_error}" if last_error else ""
    raise TimeoutError(f"Timed out waiting for {label}{detail}")
