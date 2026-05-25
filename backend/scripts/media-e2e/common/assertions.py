from __future__ import annotations

import json
from typing import Any


def api_data(payload: dict[str, Any]) -> Any:
    assert payload.get("code") == 0, json.dumps(payload, ensure_ascii=False)
    return payload.get("data")


def assert_no_raw_urls(payload: dict[str, Any]) -> None:
    serialized = json.dumps(payload, ensure_ascii=False)
    assert "sourceUrl" not in serialized, serialized
    assert "rawUrl" not in serialized, serialized


def assert_equal(actual: Any, expected: Any, message: str) -> None:
    assert actual == expected, f"{message}: expected={expected!r} actual={actual!r}"
