from __future__ import annotations

import argparse
import hashlib
import json
import random
import time
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Any
from urllib.parse import quote

import requests

from e2e_db import PgConfig, STORAGE_DB, query
from e2e_token import (
    DEFAULT_JWT_SECRET,
    DEFAULT_OSS_ISSUER,
    DEFAULT_OSS_KID,
    DEFAULT_STORAGE_TOKEN_SECRET,
    generate_access_token,
    generate_private_read_sign,
    generate_write_token,
)


@dataclass
class ScenarioResult:
    scenario: str
    passed: bool
    detail: str


@dataclass
class HttpResult:
    status: int
    headers: dict[str, str]
    text: str
    content: bytes

    def json(self) -> dict[str, Any]:
        try:
            return json.loads(self.text)
        except json.JSONDecodeError:
            return {}


class OssE2eRunner:
    def __init__(
        self,
        *,
        backend_dir: Path,
        base_url: str,
        pg: PgConfig,
        jwt_secret: str = DEFAULT_JWT_SECRET,
        storage_token_secret: str = DEFAULT_STORAGE_TOKEN_SECRET,
        oss_issuer: str = DEFAULT_OSS_ISSUER,
        oss_kid: str = DEFAULT_OSS_KID,
    ) -> None:
        self.backend_dir = backend_dir
        self.base_url = base_url.rstrip("/")
        self.pg = pg
        self.jwt_secret = jwt_secret
        self.storage_token_secret = storage_token_secret
        self.oss_issuer = oss_issuer
        self.oss_kid = oss_kid
        self.private_key_path = backend_dir / "e2e/keys/oss-private.pem"
        self.download_dir = backend_dir / "target/e2e-downloads"
        self.report_dir = backend_dir / "target/e2e-reports"
        self.results: list[ScenarioResult] = []
        self.user_token = generate_access_token(secret=jwt_secret, role="USER", user_id=1, username="oss_e2e", ttl_seconds=7200)
        self.admin_token = generate_access_token(secret=jwt_secret, role="ADMIN", user_id=2, username="oss_admin", ttl_seconds=7200)

    def run(self) -> int:
        self.download_dir.mkdir(parents=True, exist_ok=True)
        self.report_dir.mkdir(parents=True, exist_ok=True)
        started_at = time.strftime("%Y-%m-%dT%H:%M:%S%z")
        for scenario in (
            self.public_small_file,
            self.private_sign_read,
            self.write_token_scope,
            self.multipart_flow,
            self.delete,
            self.admin_gc,
            self.key_validation,
            self.dedupe_basic,
        ):
            try:
                scenario()
            except Exception as exc:
                self.add_result(scenario.__name__.replace("_", "-"), False, f"unexpected error: {exc}")

        finished_at = time.strftime("%Y-%m-%dT%H:%M:%S%z")
        self.write_report(started_at, finished_at)
        failed = [r for r in self.results if not r.passed]
        if failed:
            print("E2E failed, see target/e2e-reports/e2e-report.txt")
            return 1
        print("E2E PASS")
        return 0

    def add_result(self, name: str, passed: bool, detail: str) -> None:
        self.results.append(ScenarioResult(name, passed, detail))
        print(f"{'PASS' if passed else 'FAIL'} - {name}")

    def write_report(self, started_at: str, finished_at: str) -> None:
        passed = [r for r in self.results if r.passed]
        failed = [r for r in self.results if not r.passed]
        summary = {
            "startedAt": started_at,
            "finishedAt": finished_at,
            "total": len(self.results),
            "passed": len(passed),
            "failed": len(failed),
            "scenarios": [asdict(r) for r in self.results],
        }
        (self.report_dir / "e2e-report.json").write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
        lines = [
            f"{r.scenario}: {'PASS' if r.passed else 'FAIL'} | {r.detail}"
            for r in self.results
        ]
        (self.report_dir / "e2e-report.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")

    def object_url(self, bucket: str, key: str, suffix: str = "") -> str:
        return f"{self.base_url}/file/{bucket}/{quote(key, safe='/')}{suffix}"

    def auth_headers(self, token: str | None = None) -> dict[str, str]:
        return {"Authorization": f"Bearer {token or self.user_token}"}

    def write_token(self, bucket: str, key: str, ttl: int = 300) -> str:
        return generate_write_token(
            private_key_path=self.private_key_path,
            issuer=self.oss_issuer,
            kid=self.oss_kid,
            bucket=bucket,
            key=key,
            ttl_seconds=ttl,
        )

    def write_headers(self, bucket: str, key: str, token: str | None = None) -> dict[str, str]:
        headers = self.auth_headers()
        headers["X-Write-Token"] = token or self.write_token(bucket, key)
        return headers

    def private_sign(self, bucket: str, key: str, expires: int) -> str:
        return generate_private_read_sign(
            secret=self.storage_token_secret,
            bucket=bucket,
            key=key,
            expires=expires,
        )

    def request(
        self,
        method: str,
        url: str,
        *,
        headers: dict[str, str] | None = None,
        body: bytes | None = None,
        timeout: int = 30,
    ) -> HttpResult:
        try:
            response = requests.request(method, url, headers=headers, data=body, timeout=timeout)
            return HttpResult(response.status_code, dict(response.headers), response.text, response.content)
        except requests.RequestException as exc:
            return HttpResult(0, {}, str(exc), str(exc).encode("utf-8"))

    @staticmethod
    def sha256_hex(data: bytes) -> str:
        return hashlib.sha256(data).hexdigest()

    def public_small_file(self) -> None:
        name = "public-small-file"
        key = "e2e/hello.txt"
        content = b"hello-e2e"
        headers = self.write_headers("public", key)
        headers["Content-Type"] = "text/plain"

        put = self.request("PUT", self.object_url("public", key), headers=headers, body=content)
        meta = self.request("GET", self.object_url("public", key, "?meta=1"))
        data = self.request("GET", self.object_url("public", key))
        range_read = self.request("GET", self.object_url("public", key), headers={"Range": "bytes=0-4"})
        head = self.request("HEAD", self.object_url("public", key))
        meta_json = meta.json()
        ok = (
            put.status == 200
            and meta_json.get("code") == 0
            and meta_json.get("data", {}).get("key") == key
            and meta_json.get("data", {}).get("size") == len(content)
            and data.content == content
            and range_read.status == 206
            and range_read.content == b"hello"
            and head.status == 200
        )
        self.add_result(name, ok, f"put={put.status} meta={meta.status} get={data.status} range={range_read.status} head={head.status}")

    def private_sign_read(self) -> None:
        name = "private-sign-read"
        key = "e2e/secret.txt"
        content = b"private-e2e"
        headers = self.write_headers("private", key)
        upload = self.request("PUT", self.object_url("private", key), headers=headers, body=content)
        no_sign = self.request("GET", self.object_url("private", key))
        expires = int(time.time()) + 300
        sign = self.private_sign("private", key, expires)
        signed_suffix = f"?expires={expires}&sign={quote(sign, safe='')}"
        signed_get = self.request("GET", self.object_url("private", key, signed_suffix))
        signed_head = self.request("HEAD", self.object_url("private", key, signed_suffix))
        signed_meta = self.request("GET", self.object_url("private", key, f"?meta=1&expires={expires}&sign={quote(sign, safe='')}"))
        tamper_key = self.request("GET", self.object_url("private", "e2e/secret-evil.txt", signed_suffix))
        tamper_exp = self.request("GET", self.object_url("private", key, f"?expires={expires + 10}&sign={quote(sign, safe='')}"))
        no_sign_param = self.request("GET", self.object_url("private", key, f"?expires={expires}"))
        no_exp = self.request("GET", self.object_url("private", key, f"?sign={quote(sign, safe='')}"))
        ok = (
            upload.status == 200
            and no_sign.status == 401
            and signed_get.status == 200
            and signed_get.content == content
            and signed_head.status == 200
            and signed_meta.status == 200
            and tamper_key.status == 401
            and tamper_exp.status == 401
            and no_sign_param.status == 401
            and no_exp.status == 401
        )
        self.add_result(name, ok, f"upload={upload.status} signed_get={signed_get.status} unsigned={no_sign.status}")

    def write_token_scope(self) -> None:
        name = "write-token-scope"
        token = self.write_token("public", "e2e/scope-a.txt")
        wrong_key = self.request("PUT", self.object_url("public", "e2e/scope-b.txt"), headers=self.write_headers("public", "e2e/scope-b.txt", token), body=b"x")
        wrong_bucket = self.request("PUT", self.object_url("private", "e2e/scope-a.txt"), headers=self.write_headers("private", "e2e/scope-a.txt", token), body=b"x")
        ok = wrong_key.status == 401 and wrong_bucket.status == 401
        self.add_result(name, ok, f"wrong_key={wrong_key.status} wrong_bucket={wrong_bucket.status}")

    def multipart_flow(self) -> None:
        name = "multipart-flow"
        key = "e2e/multipart.bin"
        size = 3 * 1024 * 1024
        rng = random.Random(7)
        payload = bytes(rng.randrange(0, 256) for _ in range(size))
        digest = self.sha256_hex(payload)
        headers = self.write_headers("public", key, self.write_token("public", key, ttl=900))

        init = self.request("POST", self.object_url("public", key, f"?uploads=1&totalSize={size}&fileHash={digest}"), headers=headers)
        upload_id = init.json().get("data", {}).get("uploadId")
        part_statuses: list[int] = []
        if upload_id:
            for index in range(3):
                start = index * 1024 * 1024
                part = payload[start : start + 1024 * 1024]
                part_result = self.request(
                    "PUT",
                    self.object_url("public", key, f"?uploadId={upload_id}&partNumber={index + 1}"),
                    headers=headers,
                    body=part,
                    timeout=60,
                )
                part_statuses.append(part_result.status)
        parts = self.request("GET", self.object_url("public", key, f"?uploadId={upload_id}&parts=1&detail=1"), headers=headers) if upload_id else HttpResult(0, {}, "", b"")
        complete = self.request("POST", self.object_url("public", key, f"?uploadId={upload_id}&complete=1"), headers=headers, timeout=60) if upload_id else HttpResult(0, {}, "", b"")
        meta = self.request("GET", self.object_url("public", key, "?meta=1"))
        range_read = self.request("GET", self.object_url("public", key), headers={"Range": "bytes=1048570-1048580"})
        full = self.request("GET", self.object_url("public", key), timeout=60)
        download_path = self.download_dir / "multipart.bin"
        download_path.write_bytes(full.content)
        parts_data = parts.json().get("data", {})
        meta_data = meta.json().get("data", {})
        ok = (
            init.status == 200
            and part_statuses == [200, 200, 200]
            and complete.status == 200
            and parts_data.get("uploadedParts") == 3
            and meta_data.get("size") == size
            and range_read.status == 206
            and self.sha256_hex(full.content) == digest
        )
        self.add_result(name, ok, f"init={init.status} parts={part_statuses} complete={complete.status}")

    def delete(self) -> None:
        name = "delete"
        key = "e2e/hello.txt"
        token = self.write_token("public", key)
        deleted = self.request("DELETE", self.object_url("public", key), headers=self.write_headers("public", key, token))
        get_missing = self.request("GET", self.object_url("public", key))
        meta_missing = self.request("GET", self.object_url("public", key, "?meta=1"))
        ok = deleted.status == 200 and get_missing.status == 404 and meta_missing.status == 404
        self.add_result(name, ok, f"delete={deleted.status} get={get_missing.status} meta={meta_missing.status}")

    def admin_gc(self) -> None:
        name = "admin-gc"
        user = self.request("POST", f"{self.base_url}/api/storage/admin/gc", headers=self.auth_headers(self.user_token))
        admin = self.request("POST", f"{self.base_url}/api/storage/admin/gc", headers=self.auth_headers(self.admin_token))
        ok = user.status == 403 and admin.status == 200 and admin.json().get("code") == 0
        self.add_result(name, ok, f"user={user.status} admin={admin.status}")

    def key_validation(self) -> None:
        name = "key-validation"
        invalid_bucket_token = self.write_token("evil", "bad.txt")
        invalid_bucket = self.request(
            "PUT",
            f"{self.base_url}/file/evil/bad.txt",
            headers=self.write_headers("evil", "bad.txt", invalid_bucket_token),
            body=b"x",
        )
        dot_token = self.write_token("public", "../evil.txt")
        dot_key = self.request(
            "PUT",
            f"{self.base_url}/file/public/%2e%2e/evil.txt",
            headers=self.write_headers("public", "../evil.txt", dot_token),
            body=b"x",
        )
        dummy_token = self.write_token("public", "dummy.txt")
        blank_key = self.request(
            "PUT",
            f"{self.base_url}/file/public/%20",
            headers=self.write_headers("public", "dummy.txt", dummy_token),
            body=b"x",
        )
        ok = invalid_bucket.status == 400 and dot_key.status == 400 and blank_key.status == 400
        self.add_result(name, ok, f"bucket={invalid_bucket.status} dot={dot_key.status} blank={blank_key.status}")

    def dedupe_basic(self) -> None:
        name = "dedupe-basic"
        key_a = "e2e/dedupe-a.txt"
        key_b = "e2e/dedupe-b.txt"
        content = b"same-content-e2e"
        put_a = self.request("PUT", self.object_url("public", key_a), headers=self.write_headers("public", key_a), body=content)
        put_b = self.request("PUT", self.object_url("public", key_b), headers=self.write_headers("public", key_b), body=content)
        sql = (
            "SELECT object_key,file_hash,physical_path FROM object_meta "
            "WHERE bucket_name='public' AND object_key IN ('e2e/dedupe-a.txt','e2e/dedupe-b.txt') "
            "ORDER BY object_key;"
        )
        rows = query(self.pg, STORAGE_DB, sql)
        records = [row.split("|") for row in rows]
        ok = (
            put_a.status == 200
            and put_b.status == 200
            and len(records) == 2
            and records[0][1] == records[1][1]
            and records[0][2] == records[1][2]
        )
        self.add_result(name, ok, f"put_a={put_a.status} put_b={put_b.status} rows={len(records)}")


def main() -> int:
    parser = argparse.ArgumentParser(description="Run OSS functional e2e scenarios.")
    parser.add_argument("--backend-dir", default=".")
    parser.add_argument("--base-url", default="http://localhost:18080")
    parser.add_argument("--pg-host", default="localhost")
    parser.add_argument("--pg-port", type=int, default=5432)
    parser.add_argument("--pg-user", default="postgres")
    parser.add_argument("--pg-password", default="")
    args = parser.parse_args()

    runner = OssE2eRunner(
        backend_dir=Path(args.backend_dir).resolve(),
        base_url=args.base_url,
        pg=PgConfig(args.pg_host, args.pg_port, args.pg_user, args.pg_password),
    )
    return runner.run()


if __name__ == "__main__":
    raise SystemExit(main())
