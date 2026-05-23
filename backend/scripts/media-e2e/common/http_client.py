from __future__ import annotations

import json
from dataclasses import dataclass
from typing import Any

import requests


@dataclass
class ApiError(RuntimeError):
    method: str
    url: str
    status: int
    body: str

    def __str__(self) -> str:
        return f"{self.method} {self.url} failed with HTTP {self.status}: {self.body[:1000]}"


class HttpClient:
    def __init__(self, base_url: str, verbose: bool = False, timeout: int = 30):
        self.base_url = base_url.rstrip("/")
        self.verbose = verbose
        self.timeout = timeout
        self.session = requests.Session()

    def get(self, path: str, token: str | None = None, expected: int = 200) -> dict[str, Any]:
        return self._request("GET", path, token=token, expected=expected)

    def post(self, path: str, body: dict[str, Any] | None = None, token: str | None = None, expected: int = 200) -> dict[str, Any]:
        return self._request("POST", path, json_body=body or {}, token=token, expected=expected)

    def put_bytes(
        self,
        path_or_url: str,
        data: bytes,
        token: str,
        content_type: str,
        expected: int = 200,
    ) -> requests.Response:
        url = self._url(path_or_url)
        headers = {"Authorization": f"Bearer {token}", "Content-Type": content_type}
        if self.verbose:
            print(f"--> PUT {url} bytes={len(data)}")
        response = self.session.put(url, data=data, headers=headers, timeout=self.timeout)
        if self.verbose:
            print(f"<-- {response.status_code} {response.text[:500]}")
        if response.status_code != expected:
            raise ApiError("PUT", url, response.status_code, response.text)
        return response

    def raw_get(self, path_or_url: str, expected: int = 200) -> requests.Response:
        url = self._url(path_or_url)
        if self.verbose:
            print(f"--> GET {url}")
        response = self.session.get(url, timeout=self.timeout)
        if self.verbose:
            print(f"<-- {response.status_code} bytes={len(response.content)}")
        if response.status_code != expected:
            raise ApiError("GET", url, response.status_code, response.text)
        return response

    def _request(
        self,
        method: str,
        path: str,
        *,
        json_body: dict[str, Any] | None = None,
        token: str | None = None,
        expected: int = 200,
    ) -> dict[str, Any]:
        url = self._url(path)
        headers = {"Accept": "application/json"}
        if token:
            headers["Authorization"] = f"Bearer {token}"
        if self.verbose:
            payload = f" body={json.dumps(json_body, ensure_ascii=False)}" if json_body is not None else ""
            print(f"--> {method} {url}{payload}")
        response = self.session.request(method, url, json=json_body, headers=headers, timeout=self.timeout)
        if self.verbose:
            print(f"<-- {response.status_code} {response.text[:1000]}")
        if response.status_code != expected:
            raise ApiError(method, url, response.status_code, response.text)
        if not response.text:
            return {}
        try:
            return response.json()
        except ValueError as exc:
            raise ApiError(method, url, response.status_code, response.text) from exc

    def _url(self, path_or_url: str) -> str:
        if path_or_url.startswith("http://") or path_or_url.startswith("https://"):
            return path_or_url
        path = path_or_url if path_or_url.startswith("/") else f"/{path_or_url}"
        return f"{self.base_url}{path}"
