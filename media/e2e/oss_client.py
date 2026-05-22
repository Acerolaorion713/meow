from __future__ import annotations

from pathlib import Path
from urllib.parse import quote

import requests


class OssClient:
    def __init__(self, endpoint: str, user_jwt: str, write_token_factory):
        self.endpoint = endpoint.rstrip("/")
        self.user_jwt = user_jwt
        self.write_token_factory = write_token_factory

    def _file_url(self, bucket: str, key: str) -> str:
        return f"{self.endpoint}/file/{quote(bucket, safe='')}/{quote(key, safe='/')}"

    def put_file(self, bucket: str, key: str, path: Path) -> None:
        write_token = self.write_token_factory(bucket=bucket, key=key, action="oss:PutObject")
        resp = self.put_file_with_headers(
            bucket=bucket,
            key=key,
            path=path,
            headers={
                "Authorization": f"Bearer {write_token}",
                "Content-Type": "application/octet-stream",
            },
        )
        resp.raise_for_status()

    def put_file_with_headers(self, bucket: str, key: str, path: Path, headers: dict[str, str]) -> requests.Response:
        with path.open("rb") as f:
            resp = requests.put(
                self._file_url(bucket, key),
                headers=headers,
                data=f,
                timeout=60,
            )
        return resp

    def get_public_object(self, bucket: str, key: str) -> bytes:
        resp = requests.get(self._file_url(bucket, key), timeout=30)
        resp.raise_for_status()
        return resp.content

    def head_public_object(self, bucket: str, key: str) -> int:
        resp = requests.head(self._file_url(bucket, key), timeout=30)
        resp.raise_for_status()
        return int(resp.headers.get("Content-Length", "0"))

    def list_like_prefix_exists(self, bucket: str, keys: list[str]) -> bool:
        for key in keys:
            resp = requests.head(self._file_url(bucket, key), timeout=10)
            if resp.status_code == 200:
                return True
            if resp.status_code not in (404,):
                resp.raise_for_status()
        return False
