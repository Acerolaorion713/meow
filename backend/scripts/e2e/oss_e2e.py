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
            self.object_key_encoding,
            self.metadata_and_headers,
            self.negative_auth_and_token,
            self.range_invalid,
            self.multipart_negative,
            self.delete_physical_cleanup,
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

    @staticmethod
    def header(headers: dict[str, str], name: str) -> str | None:
        lower = name.lower()
        for key, value in headers.items():
            if key.lower() == lower:
                return value
        return None

    @staticmethod
    def sql(value: str) -> str:
        return value.replace("'", "''")

    def db_meta(self, bucket: str, key: str) -> dict[str, str] | None:
        rows = query(
            self.pg,
            STORAGE_DB,
            f"""
            SELECT file_hash, physical_path, storage_type, size, mime_type
            FROM object_meta
            WHERE bucket_name='{self.sql(bucket)}' AND object_key='{self.sql(key)}';
            """,
            separator="\t",
        )
        if not rows:
            return None
        cols = rows[0].split("\t")
        if len(cols) != 5:
            return None
        return {"fileHash": cols[0], "physicalPath": cols[1], "storageType": cols[2], "size": cols[3], "mimeType": cols[4]}

    def object_key_encoding(self) -> None:
        name = "object-key-encoding"
        keys = [
            "e2e/names/hello world.txt",
            "e2e/names/中文文件.txt",
            "e2e/names/a+b.txt",
            "e2e/names/(demo).txt",
            "e2e/names/hash#tag.txt",
            "e2e/names/percent%.txt",
        ]
        failures: list[str] = []
        for key in keys:
            content = f"encoded-key::{key}".encode("utf-8")
            digest = self.sha256_hex(content)
            put = self.request("PUT", self.object_url("public", key), headers=self.write_headers("public", key), body=content)
            data = self.request("GET", self.object_url("public", key))
            meta = self.request("GET", self.object_url("public", key, "?meta=1"))
            meta_key = meta.json().get("data", {}).get("key")
            if put.status != 200 or data.status != 200 or self.sha256_hex(data.content) != digest or meta.status != 200 or meta_key != key:
                failures.append(f"{key}: put={put.status} get={data.status} meta={meta.status} metaKey={meta_key}")
        self.add_result(name, not failures, "; ".join(failures) if failures else f"keys={len(keys)}")

    def metadata_and_headers(self) -> None:
        name = "metadata-and-headers"
        key = "e2e/headers/image.png"
        content = b"\x89PNG\r\n\x1a\nmetadata-e2e"
        digest = self.sha256_hex(content)
        headers = self.write_headers("public", key)
        headers["Content-Type"] = "image/png"
        put = self.request("PUT", self.object_url("public", key), headers=headers, body=content)
        meta = self.request("GET", self.object_url("public", key, "?meta=1"))
        data = self.request("GET", self.object_url("public", key))
        head = self.request("HEAD", self.object_url("public", key))
        meta_data = meta.json().get("data", {})
        ok = (
            put.status == 200
            and meta.status == 200
            and meta_data.get("mimeType") == "image/png"
            and data.status == 200
            and (self.header(data.headers, "Content-Type") or "").startswith("image/png")
            and head.status == 200
            and self.header(head.headers, "Content-Length") == str(len(content))
            and self.header(head.headers, "X-Object-Hash") == digest
            and self.header(head.headers, "X-Object-Bucket") == "public"
            and self.header(head.headers, "X-Object-Key") == key
            and self.header(head.headers, "Accept-Ranges") == "bytes"
        )
        self.add_result(
            name,
            ok,
            " ".join(
                [
                    f"put={put.status}",
                    f"metaMime={meta_data.get('mimeType')}",
                    f"getContentType={self.header(data.headers, 'Content-Type')}",
                    f"head={head.status}",
                    f"headLength={self.header(head.headers, 'Content-Length')}",
                    f"headHash={self.header(head.headers, 'X-Object-Hash')}",
                    f"headBucket={self.header(head.headers, 'X-Object-Bucket')}",
                    f"headKey={self.header(head.headers, 'X-Object-Key')}",
                    f"headAcceptRanges={self.header(head.headers, 'Accept-Ranges')}",
                ]
            ),
        )

    def negative_auth_and_token(self) -> None:
        name = "negative-auth-and-token"
        key = "e2e/negative/auth.txt"
        no_auth = self.request("PUT", self.object_url("public", key), headers={"X-Write-Token": self.write_token("public", key)}, body=b"x")
        no_write = self.request("PUT", self.object_url("public", key), headers=self.auth_headers(), body=b"x")
        expired_write = self.request("PUT", self.object_url("public", key), headers=self.write_headers("public", key, self.write_token("public", key, ttl=-60)), body=b"x")
        wrong_token = self.write_token("public", "e2e/negative/other.txt")
        wrong_scope = self.request("PUT", self.object_url("public", key), headers=self.write_headers("public", key, wrong_token), body=b"x")
        private_key = "e2e/negative/private.txt"
        upload_private = self.request("PUT", self.object_url("private", private_key), headers=self.write_headers("private", private_key), body=b"secret")
        expired = int(time.time()) - 10
        expired_sign = self.private_sign("private", private_key, expired)
        expired_read = self.request("GET", self.object_url("private", private_key, f"?expires={expired}&sign={quote(expired_sign, safe='')}"))
        bad_expires = int(time.time()) + 300
        bad_sign = generate_private_read_sign(secret="WrongSecretForE2eNegativeSign123456", bucket="private", key=private_key, expires=bad_expires)
        wrong_secret = self.request("GET", self.object_url("private", private_key, f"?expires={bad_expires}&sign={quote(bad_sign, safe='')}"))
        ok = (
            no_auth.status == 401
            and no_write.status == 401
            and expired_write.status == 401
            and wrong_scope.status == 401
            and upload_private.status == 200
            and expired_read.status == 401
            and wrong_secret.status == 401
        )
        self.add_result(name, ok, f"noAuth={no_auth.status} noWrite={no_write.status} expiredWrite={expired_write.status} wrongScope={wrong_scope.status} expiredRead={expired_read.status} wrongSecret={wrong_secret.status}")

    def range_invalid(self) -> None:
        name = "range-invalid"
        key = "e2e/range-invalid.txt"
        content = b"0123456789"
        put = self.request("PUT", self.object_url("public", key), headers=self.write_headers("public", key), body=content)
        too_far = self.request("GET", self.object_url("public", key), headers={"Range": "bytes=999999-1000000"})
        reversed_range = self.request("GET", self.object_url("public", key), headers={"Range": "bytes=10-1"})
        malformed = self.request("GET", self.object_url("public", key), headers={"Range": "bytes=abc"})
        ok = put.status == 200 and too_far.status == 416 and reversed_range.status in (400, 416) and malformed.status == 416
        self.add_result(name, ok, f"put={put.status} tooFar={too_far.status} reversed={reversed_range.status} malformed={malformed.status}")

    def multipart_negative(self) -> None:
        name = "multipart-negative"
        failures: list[str] = []

        def expect_status(label: str, actual: int, expected: tuple[int, ...]) -> None:
            if actual not in expected:
                failures.append(f"{label}: expected={expected} actual={actual}")

        part_size = 1024 * 1024
        payload = bytes(random.Random(31).randrange(0, 256) for _ in range(3 * part_size))
        digest = self.sha256_hex(payload)

        key_missing = "e2e/multipart-negative/missing.bin"
        headers_missing = self.write_headers("public", key_missing, self.write_token("public", key_missing, ttl=900))
        init_missing = self.request("POST", self.object_url("public", key_missing, f"?uploads=1&totalSize={len(payload)}&fileHash={digest}"), headers=headers_missing)
        upload_id = init_missing.json().get("data", {}).get("uploadId")
        if upload_id:
            self.request("PUT", self.object_url("public", key_missing, f"?uploadId={upload_id}&partNumber=1"), headers=headers_missing, body=payload[:part_size])
            self.request("PUT", self.object_url("public", key_missing, f"?uploadId={upload_id}&partNumber=3"), headers=headers_missing, body=payload[2 * part_size:])
            complete = self.request("POST", self.object_url("public", key_missing, f"?uploadId={upload_id}&complete=1"), headers=headers_missing)
            expect_status("missing-part-complete", complete.status, (400,))
        else:
            failures.append(f"missing init failed: {init_missing.status}")

        key_size = "e2e/multipart-negative/size.bin"
        headers_size = self.write_headers("public", key_size, self.write_token("public", key_size, ttl=900))
        init_size = self.request("POST", self.object_url("public", key_size, f"?uploads=1&totalSize={len(payload) - 1}&fileHash={digest}"), headers=headers_size)
        upload_id = init_size.json().get("data", {}).get("uploadId")
        if upload_id:
            for part_number in range(1, 4):
                start = (part_number - 1) * part_size
                self.request("PUT", self.object_url("public", key_size, f"?uploadId={upload_id}&partNumber={part_number}"), headers=headers_size, body=payload[start:start + part_size])
            complete = self.request("POST", self.object_url("public", key_size, f"?uploadId={upload_id}&complete=1"), headers=headers_size)
            expect_status("total-size-complete", complete.status, (400,))
        else:
            failures.append(f"size init failed: {init_size.status}")

        key_hash = "e2e/multipart-negative/hash.bin"
        bad_digest = "0" * 64 if digest != "0" * 64 else "1" * 64
        headers_hash = self.write_headers("public", key_hash, self.write_token("public", key_hash, ttl=900))
        init_hash = self.request("POST", self.object_url("public", key_hash, f"?uploads=1&totalSize={len(payload)}&fileHash={bad_digest}"), headers=headers_hash)
        upload_id = init_hash.json().get("data", {}).get("uploadId")
        if upload_id:
            for part_number in range(1, 4):
                start = (part_number - 1) * part_size
                self.request("PUT", self.object_url("public", key_hash, f"?uploadId={upload_id}&partNumber={part_number}"), headers=headers_hash, body=payload[start:start + part_size])
            complete = self.request("POST", self.object_url("public", key_hash, f"?uploadId={upload_id}&complete=1"), headers=headers_hash)
            expect_status("file-hash-complete", complete.status, (400,))
        else:
            failures.append(f"hash init failed: {init_hash.status}")

        key_small = "e2e/multipart-negative/small-part.bin"
        small_payload = b"tiny"
        small_full_hash = self.sha256_hex(small_payload + payload[:part_size])
        headers_small = self.write_headers("public", key_small, self.write_token("public", key_small, ttl=900))
        init_small = self.request("POST", self.object_url("public", key_small, f"?uploads=1&totalSize={len(small_payload) + part_size}&fileHash={small_full_hash}"), headers=headers_small)
        upload_id = init_small.json().get("data", {}).get("uploadId")
        if upload_id:
            small_part = self.request("PUT", self.object_url("public", key_small, f"?uploadId={upload_id}&partNumber=1"), headers=headers_small, body=small_payload)
            expect_status("non-last-small-part", small_part.status, (400,))
        else:
            failures.append(f"small init failed: {init_small.status}")

        self.add_result(name, not failures, "; ".join(failures) if failures else "negative multipart assertions passed")

    def delete_physical_cleanup(self) -> None:
        name = "delete-physical-cleanup"
        failures: list[str] = []
        key_a = "e2e/delete-cleanup/a.txt"
        key_b = "e2e/delete-cleanup/b.txt"
        content_a = b"delete-cleanup-unique-a-20260513"
        content_b = b"delete-cleanup-unique-b-20260513"
        self.request("PUT", self.object_url("public", key_a), headers=self.write_headers("public", key_a), body=content_a)
        self.request("PUT", self.object_url("public", key_b), headers=self.write_headers("public", key_b), body=content_b)
        meta_a = self.db_meta("public", key_a)
        meta_b = self.db_meta("public", key_b)
        if not meta_a or not meta_b:
            failures.append("missing DB metadata for A/B")
        else:
            path_a = Path(meta_a["physicalPath"])
            path_b = Path(meta_b["physicalPath"])
            delete_a = self.request("DELETE", self.object_url("public", key_a), headers=self.write_headers("public", key_a))
            if delete_a.status != 200 or path_a.exists() or not path_b.exists() or self.db_meta("public", key_a) is not None:
                failures.append(f"unique delete failed: deleteA={delete_a.status} pathAExists={path_a.exists()} pathBExists={path_b.exists()}")

        key_c = "e2e/delete-cleanup/c.txt"
        key_d = "e2e/delete-cleanup/d.txt"
        shared = b"delete-cleanup-shared-20260513"
        self.request("PUT", self.object_url("public", key_c), headers=self.write_headers("public", key_c), body=shared)
        self.request("PUT", self.object_url("public", key_d), headers=self.write_headers("public", key_d), body=shared)
        meta_c = self.db_meta("public", key_c)
        meta_d = self.db_meta("public", key_d)
        if not meta_c or not meta_d:
            failures.append("missing DB metadata for C/D")
        elif meta_c["physicalPath"] != meta_d["physicalPath"]:
            failures.append("shared C/D did not dedupe to same physicalPath")
        else:
            shared_path = Path(meta_c["physicalPath"])
            delete_c = self.request("DELETE", self.object_url("public", key_c), headers=self.write_headers("public", key_c))
            if delete_c.status != 200 or not shared_path.exists():
                failures.append(f"shared delete C failed: deleteC={delete_c.status} sharedPathExists={shared_path.exists()}")
            delete_d = self.request("DELETE", self.object_url("public", key_d), headers=self.write_headers("public", key_d))
            if delete_d.status != 200 or shared_path.exists():
                failures.append(f"shared delete D failed: deleteD={delete_d.status} sharedPathExists={shared_path.exists()}")
        self.add_result(name, not failures, "; ".join(failures) if failures else "physical cleanup verified")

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
