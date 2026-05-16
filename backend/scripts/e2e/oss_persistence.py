from __future__ import annotations

import argparse
import hashlib
import json
import random
import re
import time
from dataclasses import asdict, dataclass, field
from pathlib import Path
from typing import Any
from urllib.parse import quote

import requests

from e2e_db import PgConfig, STORAGE_DB, query
from e2e_token import (
    DEFAULT_CREDENTIAL_ISSUER,
    DEFAULT_CREDENTIAL_KID,
    DEFAULT_CREDENTIAL_PASSPHRASE,
    DEFAULT_JWT_SECRET,
    DEFAULT_STORAGE_TOKEN_SECRET,
    generate_access_token,
    generate_private_read_sign,
    generate_write_token,
)


@dataclass
class PersistedObject:
    bucket: str
    key: str
    expectedSha256: str
    expectedSize: int
    expectedContentType: str
    private: bool
    storageType: str
    physicalPath: str
    fileHash: str
    contentPreviewHex: str = ""


@dataclass
class PersistenceReport:
    stage: str
    checkedObjects: int = 0
    failures: int = 0
    passed: bool = False
    details: list[str] = field(default_factory=list)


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


class OssPersistenceRunner:
    def __init__(
        self,
        *,
        backend_dir: Path,
        base_url: str,
        pg: PgConfig,
        jwt_secret: str = DEFAULT_JWT_SECRET,
        storage_token_secret: str = DEFAULT_STORAGE_TOKEN_SECRET,
    ) -> None:
        self.backend_dir = backend_dir
        self.base_url = base_url.rstrip("/")
        self.pg = pg
        self.storage_token_secret = storage_token_secret
        self.private_key_path = backend_dir / "e2e/keys/credential-private-encrypted.pem"
        self.report_dir = backend_dir / "target/e2e-reports"
        self.manifest_path = self.report_dir / "persistence-manifest.json"
        self.user_token = generate_access_token(secret=jwt_secret, role="USER", user_id=1, username="oss_persistence", ttl_seconds=7200)

    def seed(self) -> int:
        self.report_dir.mkdir(parents=True, exist_ok=True)
        objects: list[PersistedObject] = []
        failures: list[str] = []

        seeds: list[tuple[str, str, bytes, str, bool]] = [
            ("public", "e2e/persistence/public.txt", b"persistence-public-v1", "text/plain", False),
            ("private", "e2e/persistence/private.txt", b"persistence-private-v1", "text/plain", True),
        ]
        for bucket, key, content, content_type, is_private in seeds:
            obj, error = self._put_and_verify_seed(bucket, key, content, content_type, is_private)
            if error:
                failures.append(error)
            elif obj:
                objects.append(obj)

        multipart_obj, multipart_error = self._seed_multipart()
        if multipart_error:
            failures.append(multipart_error)
        elif multipart_obj:
            objects.append(multipart_obj)

        special_keys = [
            "e2e/persistence/names/hello world.txt",
            "e2e/persistence/names/中文文件.txt",
            "e2e/persistence/names/a+b.txt",
            "e2e/persistence/names/(demo).txt",
            "e2e/persistence/names/hash#tag.txt",
            "e2e/persistence/names/percent%.txt",
        ]
        for key in special_keys:
            content = f"persistence-name::{key}".encode("utf-8")
            obj, error = self._put_and_verify_seed("public", key, content, "text/plain; charset=utf-8", False)
            if error:
                failures.append(error)
            elif obj:
                objects.append(obj)

        manifest = {
            "generatedAt": time.strftime("%Y-%m-%dT%H:%M:%S%z"),
            "objects": [asdict(obj) for obj in objects],
        }
        self.manifest_path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

        report = PersistenceReport(stage="seed", checkedObjects=len(objects), failures=len(failures), passed=not failures, details=failures)
        self._write_report(report)
        print(f"{'PASS' if report.passed else 'FAIL'} - persistence seed")
        return 0 if report.passed else 1

    def verify(self, stage: str) -> int:
        if not self.manifest_path.exists():
            report = PersistenceReport(stage=stage, failures=1, passed=False, details=[f"missing manifest: {self.manifest_path}"])
            self._write_report(report)
            return 1
        manifest = json.loads(self.manifest_path.read_text(encoding="utf-8"))
        objects = [PersistedObject(**item) for item in manifest.get("objects", [])]
        report = PersistenceReport(stage=stage, checkedObjects=len(objects))

        for obj in objects:
            self._verify_object(obj, report)

        report.passed = report.failures == 0
        self._write_report(report)
        print(f"{'PASS' if report.passed else 'FAIL'} - persistence verify {stage}")
        return 0 if report.passed else 1

    def _put_and_verify_seed(self, bucket: str, key: str, content: bytes, content_type: str, is_private: bool) -> tuple[PersistedObject | None, str | None]:
        headers = self.write_headers(bucket, key)
        headers["Content-Type"] = content_type
        put = self.request("PUT", self.object_url(bucket, key), headers=headers, body=content)
        if put.status != 200:
            return None, f"seed PUT failed for {bucket}/{key}: status={put.status} body={put.text[:200]}"
        meta = self.request("GET", self.object_url(bucket, key, self._read_suffix(bucket, key, is_private, meta=True)))
        get = self.request("GET", self.object_url(bucket, key, self._read_suffix(bucket, key, is_private)))
        if is_private:
            unsigned = self.request("GET", self.object_url(bucket, key))
            if unsigned.status != 401:
                return None, f"private unsigned GET should be 401 for {bucket}/{key}: status={unsigned.status}"
        meta_data = meta.json().get("data", {})
        digest = self.sha256_hex(content)
        if meta.status != 200 or meta_data.get("key") != key or get.status != 200 or self.sha256_hex(get.content) != digest:
            return None, f"seed verification failed for {bucket}/{key}: meta={meta.status} get={get.status} metaKey={meta_data.get('key')}"
        db = self._db_meta(bucket, key)
        if not db:
            return None, f"missing DB object_meta after seed for {bucket}/{key}"
        return PersistedObject(
            bucket=bucket,
            key=key,
            expectedSha256=digest,
            expectedSize=len(content),
            expectedContentType=content_type,
            private=is_private,
            storageType=db["storageType"],
            physicalPath=db["physicalPath"],
            fileHash=db["fileHash"],
            contentPreviewHex=content[:16].hex(),
        ), None

    def _seed_multipart(self) -> tuple[PersistedObject | None, str | None]:
        bucket = "public"
        key = "e2e/persistence/multipart.bin"
        size = 3 * 1024 * 1024
        rng = random.Random(20260513)
        payload = bytes(rng.randrange(0, 256) for _ in range(size))
        digest = self.sha256_hex(payload)
        headers = self.write_headers(bucket, key, self.write_token(bucket, key, ttl=900))
        init = self.request("POST", self.object_url(bucket, key, f"?uploads=1&contentType=application/octet-stream&totalSize={size}&fileHash={digest}"), headers=headers, timeout=60)
        upload_id = init.json().get("data", {}).get("uploadId")
        if init.status != 200 or not upload_id:
            return None, f"multipart seed init failed: status={init.status} body={init.text[:200]}"
        statuses = []
        for part_number in range(1, 4):
            start = (part_number - 1) * 1024 * 1024
            part = payload[start : start + 1024 * 1024]
            part_result = self.request("PUT", self.object_url(bucket, key, f"?uploadId={upload_id}&partNumber={part_number}"), headers=headers, body=part, timeout=60)
            statuses.append(part_result.status)
        complete = self.request("POST", self.object_url(bucket, key, f"?uploadId={upload_id}&complete=1"), headers=headers, timeout=60)
        full = self.request("GET", self.object_url(bucket, key), timeout=60)
        if statuses != [200, 200, 200] or complete.status != 200 or full.status != 200 or self.sha256_hex(full.content) != digest:
            return None, f"multipart seed failed: parts={statuses} complete={complete.status} full={full.status}"
        db = self._db_meta(bucket, key)
        if not db:
            return None, f"missing DB object_meta after multipart seed for {bucket}/{key}"
        return PersistedObject(
            bucket=bucket,
            key=key,
            expectedSha256=digest,
            expectedSize=size,
            expectedContentType="application/octet-stream",
            private=False,
            storageType=db["storageType"],
            physicalPath=db["physicalPath"],
            fileHash=db["fileHash"],
            contentPreviewHex=payload[:16].hex(),
        ), None

    def _verify_object(self, obj: PersistedObject, report: PersistenceReport) -> None:
        label = f"{obj.bucket}/{obj.key}"
        db = self._db_meta(obj.bucket, obj.key)
        if not db:
            self._fail(report, f"missing DB row for {label}")
            return
        for field_name, expected, actual in (
            ("fileHash", obj.fileHash, db["fileHash"]),
            ("size", str(obj.expectedSize), db["size"]),
            ("storageType", obj.storageType, db["storageType"]),
            ("physicalPath", obj.physicalPath, db["physicalPath"]),
        ):
            if expected != actual:
                self._fail(report, f"DB {field_name} changed for {label}: expected={expected} actual={actual}")
        if not Path(obj.physicalPath).exists():
            self._fail(report, f"physical_path missing for {label}: {obj.physicalPath}")

        suffix = self._read_suffix(obj.bucket, obj.key, obj.private)
        meta_suffix = self._read_suffix(obj.bucket, obj.key, obj.private, meta=True)
        meta = self.request("GET", self.object_url(obj.bucket, obj.key, meta_suffix))
        head = self.request("HEAD", self.object_url(obj.bucket, obj.key, suffix))
        if obj.private:
            unsigned = self.request("GET", self.object_url(obj.bucket, obj.key))
            if unsigned.status != 401:
                self._fail(report, f"private unsigned GET should be 401 for {label}: status={unsigned.status}")
        data = self.request("GET", self.object_url(obj.bucket, obj.key, suffix), timeout=60)
        range_end = min(4, obj.expectedSize - 1)
        range_get = self.request("GET", self.object_url(obj.bucket, obj.key, suffix), headers={"Range": f"bytes=0-{range_end}"}, timeout=60)

        meta_data = meta.json().get("data", {})
        if meta.status != 200 or meta_data.get("key") != obj.key:
            self._fail(report, f"meta failed for {label}: status={meta.status} key={meta_data.get('key')}")
        if head.status != 200:
            self._fail(report, f"HEAD failed for {label}: status={head.status}")
        if data.status != 200 or self.sha256_hex(data.content) != obj.expectedSha256:
            self._fail(report, f"GET digest failed for {label}: status={data.status} sha={self.sha256_hex(data.content) if data.content else 'empty'}")
        if range_get.status != 206 or range_get.content != data.content[: range_end + 1]:
            self._fail(report, f"Range failed for {label}: status={range_get.status} len={len(range_get.content)}")

    def _read_suffix(self, bucket: str, key: str, is_private: bool, *, meta: bool = False) -> str:
        prefix = "?meta=1" if meta else ""
        if not is_private:
            return prefix
        expires = int(time.time()) + 300
        sign = generate_private_read_sign(secret=self.storage_token_secret, bucket=bucket, key=key, expires=expires)
        sep = "&" if prefix else "?"
        return f"{prefix}{sep}expires={expires}&sign={quote(sign, safe='')}"

    def object_url(self, bucket: str, key: str, suffix: str = "") -> str:
        return f"{self.base_url}/file/{bucket}/{quote(key, safe='/')}{suffix}"

    def write_token(self, bucket: str, key: str, ttl: int = 300, action: str = "oss:PutObject") -> str:
        return generate_write_token(
            private_key_path=self.private_key_path,
            issuer=DEFAULT_CREDENTIAL_ISSUER,
            kid=DEFAULT_CREDENTIAL_KID,
            bucket=bucket,
            key=key,
            action=action,
            ttl_seconds=ttl,
            passphrase=DEFAULT_CREDENTIAL_PASSPHRASE,
        )

    def write_headers(self, bucket: str, key: str, token: str | None = None, action: str = "oss:PutObject") -> dict[str, str]:
        return {"Authorization": f"Bearer {self.user_token}", "X-Write-Token": token or self.write_token(bucket, key, action=action)}

    def request(self, method: str, url: str, *, headers: dict[str, str] | None = None, body: bytes | None = None, timeout: int = 30) -> HttpResult:
        try:
            response = requests.request(method, url, headers=headers, data=body, timeout=timeout)
            return HttpResult(response.status_code, dict(response.headers), response.text, response.content)
        except requests.RequestException as exc:
            return HttpResult(0, {}, str(exc), str(exc).encode("utf-8"))

    def _db_meta(self, bucket: str, key: str) -> dict[str, str] | None:
        rows = query(
            self.pg,
            STORAGE_DB,
            f"""
            SELECT file_hash, storage_type, physical_path, size
            FROM object_meta
            WHERE bucket_name='{self._sql(bucket)}' AND object_key='{self._sql(key)}';
            """,
            separator="\t",
        )
        if not rows:
            return None
        cols = rows[0].split("\t")
        if len(cols) != 4:
            return None
        return {"fileHash": cols[0], "storageType": cols[1], "physicalPath": cols[2], "size": cols[3]}

    @staticmethod
    def _fail(report: PersistenceReport, detail: str) -> None:
        report.failures += 1
        report.details.append(detail)

    @staticmethod
    def _sql(value: str) -> str:
        return value.replace("'", "''")

    @staticmethod
    def sha256_hex(data: bytes) -> str:
        return hashlib.sha256(data).hexdigest()

    def _write_report(self, report: PersistenceReport) -> None:
        data = asdict(report)
        data["generatedAt"] = time.strftime("%Y-%m-%dT%H:%M:%S%z")
        safe_stage = re.sub(r"[^A-Za-z0-9_.-]+", "-", report.stage)
        (self.report_dir / f"persistence-report-{safe_stage}.json").write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        lines = [
            f"stage={report.stage}",
            f"passed={report.passed}",
            f"checkedObjects={report.checkedObjects}",
            f"failures={report.failures}",
            "details=" + json.dumps(report.details, ensure_ascii=False, separators=(",", ":")),
        ]
        (self.report_dir / f"persistence-report-{safe_stage}.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser(description="Run OSS persistence seed/verify stages.")
    parser.add_argument("--backend-dir", default=".")
    parser.add_argument("--base-url", default="http://localhost:18080")
    parser.add_argument("--mode", choices=("seed", "verify"), required=True)
    parser.add_argument("--stage", default="manual")
    parser.add_argument("--pg-host", default="localhost")
    parser.add_argument("--pg-port", type=int, default=5432)
    parser.add_argument("--pg-user", default="postgres")
    parser.add_argument("--pg-password", default="")
    args = parser.parse_args()
    runner = OssPersistenceRunner(
        backend_dir=Path(args.backend_dir).resolve(),
        base_url=args.base_url,
        pg=PgConfig(args.pg_host, args.pg_port, args.pg_user, args.pg_password),
    )
    if args.mode == "seed":
        return runner.seed()
    return runner.verify(args.stage)


if __name__ == "__main__":
    raise SystemExit(main())
