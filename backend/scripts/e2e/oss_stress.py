from __future__ import annotations

import argparse
import hashlib
import json
import random
import statistics
import time
import uuid
from concurrent.futures import ThreadPoolExecutor, as_completed
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Callable
from urllib.parse import quote

import requests

from e2e_db import PgConfig, STORAGE_DB, exec_sql, query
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
class Metric:
    lat: float
    status: int
    bytes: int = 0
    expected_reject: bool = False


@dataclass
class ValidationResult:
    name: str
    passed: bool
    detail: str
    data: dict[str, int | str]


@dataclass
class StressResponse:
    metric: Metric
    text: str
    content: bytes

    def json(self) -> dict:
        try:
            return json.loads(self.text)
        except json.JSONDecodeError:
            return {}


class OssStressRunner:
    def __init__(
        self,
        *,
        backend_dir: Path,
        base_url: str,
        pg: PgConfig,
        workload: str,
        concurrency: int,
        requests_per_worker: int,
        file_size_kb: int,
        multipart_file_size_mb: int,
        part_size_mb: int,
        duration_seconds: int,
    ) -> None:
        self.backend_dir = backend_dir
        self.base_url = base_url.rstrip("/")
        self.pg = pg
        self.workload = workload
        self.concurrency = concurrency
        self.requests_per_worker = requests_per_worker
        self.file_size_kb = file_size_kb
        self.multipart_file_size_mb = multipart_file_size_mb
        self.part_size_mb = part_size_mb
        self.duration_seconds = duration_seconds
        self.report_dir = backend_dir / "target/e2e-reports"
        self.storage_base = (backend_dir / "target/e2e-storage").resolve()
        self.private_key_path = backend_dir / "e2e/keys/credential-private-encrypted.pem"
        self.metrics: list[Metric] = []
        self.validations: list[ValidationResult] = []
        self.uploaded = 0
        self.downloaded = 0
        self.token = generate_access_token(secret=DEFAULT_JWT_SECRET, role="USER", user_id=1, username="oss_e2e", ttl_seconds=7200)
        self.admin_token = generate_access_token(secret=DEFAULT_JWT_SECRET, role="ADMIN", user_id=2, username="oss_admin", ttl_seconds=7200)

    def run(self) -> int:
        self.report_dir.mkdir(parents=True, exist_ok=True)
        started = time.time()
        started_at = time.strftime("%Y-%m-%dT%H:%M:%S%z")
        print(f"==> Running OSS stress workload: {self.workload}")

        workloads: dict[str, Callable[[], None]] = {
            "small-object-mixed": self.run_small_object_mixed,
            "same-key-race": self.run_same_key_race,
            "same-key-put-delete-race": self.run_same_key_put_delete_race,
            "dedupe-race": self.run_dedupe_race,
            "multipart-heavy": lambda: self.run_multipart(concurrent_parts=False),
            "multipart-concurrent-parts": lambda: self.run_multipart(concurrent_parts=True),
            "range-read-heavy": self.run_range_read_heavy,
            "private-read-sign-heavy": self.run_private_read_sign_heavy,
            "gc-with-residue": self.run_gc_with_residue,
        }
        if self.workload == "all":
            for fn in workloads.values():
                fn()
        elif self.workload in workloads:
            workloads[self.workload]()
        else:
            raise ValueError(f"Unknown workload: {self.workload}")

        finished = time.time()
        finished_at = time.strftime("%Y-%m-%dT%H:%M:%S%z")
        report = self.build_report(started, finished, started_at, finished_at)
        self.write_report(report)
        print(f"Stress done: {self.workload}")
        return 1 if report["unexpectedFailed"] > 0 else 0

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
        return {
            "Authorization": f"Bearer {self.token}",
            "X-Write-Token": token or self.write_token(bucket, key, action=action),
        }

    def admin_headers(self) -> dict[str, str]:
        return {"Authorization": f"Bearer {self.admin_token}"}

    def request(
        self,
        method: str,
        url: str,
        *,
        headers: dict[str, str] | None = None,
        body: bytes | None = None,
        timeout: int = 30,
        expected_reject: bool = False,
    ) -> StressResponse:
        start = time.perf_counter()
        try:
            response = requests.request(method, url, headers=headers, data=body, timeout=timeout)
            elapsed = (time.perf_counter() - start) * 1000
            return StressResponse(Metric(elapsed, response.status_code, len(response.content), expected_reject), response.text, response.content)
        except requests.RequestException as exc:
            elapsed = (time.perf_counter() - start) * 1000
            message = str(exc).encode("utf-8")
            return StressResponse(Metric(elapsed, 0, len(message), expected_reject), str(exc), message)

    def add(self, response: StressResponse) -> StressResponse:
        self.metrics.append(response.metric)
        return response

    @staticmethod
    def sha256_hex(data: bytes) -> str:
        return hashlib.sha256(data).hexdigest()

    @staticmethod
    def random_bytes(size: int, seed: int) -> bytes:
        rng = random.Random(seed)
        return bytes(rng.randrange(0, 256) for _ in range(size))

    def run_parallel_workers(self, worker_fn: Callable[[int], tuple[list[Metric], int, int]]) -> None:
        with ThreadPoolExecutor(max_workers=self.concurrency) as executor:
            futures = [executor.submit(worker_fn, worker) for worker in range(1, self.concurrency + 1)]
            for future in as_completed(futures):
                metrics, uploaded, downloaded = future.result()
                self.metrics.extend(metrics)
                self.uploaded += uploaded
                self.downloaded += downloaded

    def add_validation(self, name: str, passed: bool, detail: str, data: dict[str, int | str] | None = None) -> None:
        print(f"{'PASS' if passed else 'FAIL'} - {name} validation: {detail}")
        self.validations.append(ValidationResult(name=name, passed=passed, detail=detail, data=data or {}))

    @staticmethod
    def sql(value: str) -> str:
        return value.replace("'", "''")

    def db_scalar_int(self, sql: str) -> int:
        rows = query(self.pg, STORAGE_DB, sql)
        return int(rows[0]) if rows else 0

    def db_meta(self, bucket: str, key: str) -> dict[str, str] | None:
        rows = query(
            self.pg,
            STORAGE_DB,
            f"""
            SELECT file_hash, physical_path, storage_type, size
            FROM object_meta
            WHERE bucket_name='{self.sql(bucket)}' AND object_key='{self.sql(key)}';
            """,
            separator="\t",
        )
        if not rows:
            return None
        cols = rows[0].split("\t")
        if len(cols) != 4:
            return None
        return {"fileHash": cols[0], "physicalPath": cols[1], "storageType": cols[2], "size": cols[3]}

    def ordinary_orphan_count(self) -> int:
        referenced = set(query(self.pg, STORAGE_DB, "SELECT DISTINCT file_hash FROM object_meta WHERE storage_type='file';"))
        parts = (self.storage_base / "parts").resolve()
        manifest = (self.storage_base / "manifest").resolve()
        count = 0
        if not self.storage_base.exists():
            return 0
        for path in self.storage_base.rglob("*"):
            if not path.is_file():
                continue
            resolved = path.resolve()
            try:
                resolved.relative_to(parts)
                continue
            except ValueError:
                pass
            try:
                resolved.relative_to(manifest)
                continue
            except ValueError:
                pass
            if len(path.name) == 64 and all(c in "0123456789abcdef" for c in path.name) and path.name not in referenced:
                count += 1
        return count
    def run_small_object_mixed(self) -> None:
        def worker(worker_id: int) -> tuple[list[Metric], int, int]:
            metrics: list[Metric] = []
            uploaded = 0
            downloaded = 0
            validation_failures = 0
            sampled = 0
            for i in range(1, self.requests_per_worker + 1):
                key = f"e2e/stress/small-{worker_id}-{i}.bin"
                payload = self.random_bytes(self.file_size_kb * 1024, worker_id * 1000 + i)
                headers = self.write_headers("public", key)
                delete_headers = self.write_headers("public", key, action="oss:DeleteObject")
                put = self.request("PUT", self.object_url("public", key), headers=headers, body=payload)
                metrics.append(put.metric)
                uploaded += len(payload)
                meta = self.request("GET", self.object_url("public", key, "?meta=1"))
                range_get = self.request("GET", self.object_url("public", key), headers={"Range": "bytes=0-1023"})
                full = self.request("GET", self.object_url("public", key))
                delete = self.request("DELETE", self.object_url("public", key), headers=delete_headers)
                metrics.extend([meta.metric, range_get.metric, full.metric, delete.metric])
                downloaded += len(full.content)
                missing = self.request("GET", self.object_url("public", key))
                if i <= 2:
                    sampled += 1
                    if put.metric.status != 200 or full.metric.status != 200 or self.sha256_hex(full.content) != self.sha256_hex(payload):
                        validation_failures += 1
                    if range_get.metric.status != 206 or range_get.content != payload[:1024]:
                        validation_failures += 1
                    if delete.metric.status != 200 or missing.metric.status != 404:
                        validation_failures += 1
            self.add_validation(
                f"small-object-mixed-worker-{worker_id}",
                validation_failures == 0,
                f"sampled={sampled} failures={validation_failures}",
                {"sampled": sampled, "failures": validation_failures},
            )
            return metrics, uploaded, downloaded

        self.run_parallel_workers(worker)

    def run_same_key_race(self) -> None:
        key = "e2e/stress/same-key.txt"
        legal_payloads = {f"same-key-{worker_id}-{i}".encode("utf-8") for worker_id in range(1, self.concurrency + 1) for i in range(1, self.requests_per_worker + 1)}

        def worker(worker_id: int) -> tuple[list[Metric], int, int]:
            metrics: list[Metric] = []
            for i in range(1, self.requests_per_worker + 1):
                headers = self.write_headers("public", key)
                payload = f"same-key-{worker_id}-{i}".encode("utf-8")
                metrics.append(self.request("PUT", self.object_url("public", key), headers=headers, body=payload).metric)
            return metrics, 0, 0

        self.run_parallel_workers(worker)
        meta_response = self.add(self.request("GET", self.object_url("public", key, "?meta=1")))
        final = self.add(self.request("GET", self.object_url("public", key)))
        row_count = self.db_scalar_int("SELECT COUNT(1) FROM object_meta WHERE bucket_name='public' AND object_key='e2e/stress/same-key.txt';")
        meta_size = meta_response.json().get("data", {}).get("size")
        orphan_count = self.ordinary_orphan_count()
        passed = final.metric.status == 200 and final.content in legal_payloads and meta_size == len(final.content) and row_count == 1 and orphan_count == 0
        self.add_validation(
            "same-key-race",
            passed,
            f"finalStatus={final.metric.status} legal={final.content in legal_payloads} metaSize={meta_size} finalSize={len(final.content)} rows={row_count} orphanObjectFiles={orphan_count}",
            {"finalStatus": final.metric.status, "finalSize": len(final.content), "rowCount": row_count, "orphanObjectFiles": orphan_count},
        )

    def run_same_key_put_delete_race(self) -> None:
        key = "e2e/stress/same-key-put-delete.txt"
        legal_payloads = {
            f"same-key-put-delete-{worker_id}-{i}".encode("utf-8")
            for worker_id in range(1, self.concurrency + 1)
            for i in range(1, self.requests_per_worker + 1)
        }
        legal_hashes = {self.sha256_hex(payload) for payload in legal_payloads}

        def worker(worker_id: int) -> tuple[list[Metric], int, int]:
            metrics: list[Metric] = []
            rng = random.Random(worker_id * 7919)
            headers = self.write_headers("public", key)
            delete_headers = self.write_headers("public", key, action="oss:DeleteObject")
            for i in range(1, self.requests_per_worker + 1):
                if rng.random() < 0.55:
                    payload = f"same-key-put-delete-{worker_id}-{i}".encode("utf-8")
                    response = self.request("PUT", self.object_url("public", key), headers=headers, body=payload)
                    metrics.append(response.metric)
                else:
                    response = self.request("DELETE", self.object_url("public", key), headers=delete_headers, expected_reject=True)
                    metrics.append(response.metric)
            return metrics, 0, 0

        self.run_parallel_workers(worker)
        meta = self.request("GET", self.object_url("public", key, "?meta=1"), expected_reject=True)
        final = self.request("GET", self.object_url("public", key), expected_reject=True)
        self.metrics.extend([meta.metric, final.metric])
        row_count = self.db_scalar_int("SELECT COUNT(1) FROM object_meta WHERE bucket_name='public' AND object_key='e2e/stress/same-key-put-delete.txt';")
        orphan_count = self.ordinary_orphan_count()
        server_errors = sum(1 for metric in self.metrics if metric.status == 0 or metric.status >= 500)
        meta_data = meta.json().get("data", {})
        final_hash = self.sha256_hex(final.content) if final.metric.status == 200 else ""
        exists_state_ok = (
            final.metric.status == 200
            and meta.metric.status == 200
            and row_count == 1
            and final.content in legal_payloads
            and meta_data.get("fileHash") in legal_hashes
            and meta_data.get("fileHash") == final_hash
        )
        missing_state_ok = final.metric.status == 404 and meta.metric.status == 404 and row_count == 0
        passed = server_errors == 0 and orphan_count == 0 and (exists_state_ok or missing_state_ok)
        self.add_validation(
            "same-key-put-delete-race",
            passed,
            f"finalStatus={final.metric.status} metaStatus={meta.metric.status} rows={row_count} finalHash={final_hash} serverErrors={server_errors} orphanObjectFiles={orphan_count}",
            {
                "finalStatus": final.metric.status,
                "metaStatus": meta.metric.status,
                "rowCount": row_count,
                "serverErrors": server_errors,
                "orphanObjectFiles": orphan_count,
            },
        )

    def run_dedupe_race(self) -> None:
        payload = b"dedupe-race-content"

        def worker(worker_id: int) -> tuple[list[Metric], int, int]:
            metrics: list[Metric] = []
            for i in range(1, self.requests_per_worker + 1):
                key = f"e2e/stress/dedupe-{worker_id}-{i}.txt"
                metrics.append(self.request("PUT", self.object_url("public", key), headers=self.write_headers("public", key), body=payload).metric)
            return metrics, len(payload) * self.requests_per_worker, 0

        self.run_parallel_workers(worker)
        self.validate_dedupe_race()

    def validate_dedupe_race(self) -> None:
        rows = query(
            self.pg,
            STORAGE_DB,
            """
            SELECT COUNT(DISTINCT file_hash), COUNT(DISTINCT physical_path)
            FROM object_meta
            WHERE bucket_name='public'
              AND object_key LIKE 'e2e/stress/dedupe-%';
            """,
        )
        distinct_hash = 0
        distinct_path = 0
        if rows:
            cols = rows[0].split("|")
            distinct_hash = int(cols[0])
            distinct_path = int(cols[1])
        passed = distinct_hash == 1 and distinct_path == 1
        detail = f"distinct_file_hash={distinct_hash} distinct_physical_path={distinct_path}"
        self.add_validation("dedupe-race", passed, detail, {"distinctFileHash": distinct_hash, "distinctPhysicalPath": distinct_path})

    def run_multipart(self, *, concurrent_parts: bool) -> None:
        size = self.multipart_file_size_mb * 1024 * 1024
        part_size = self.part_size_mb * 1024 * 1024
        payload = self.random_bytes(size, 42 if not concurrent_parts else 43)
        digest = self.sha256_hex(payload)
        key = f"e2e/stress/multipart-{uuid.uuid4().hex}.bin"
        headers = self.write_headers("public", key, self.write_token("public", key, ttl=900))
        init = self.add(self.request("POST", self.object_url("public", key, f"?uploads=1&totalSize={size}&fileHash={digest}"), headers=headers, timeout=60))
        upload_id = init.json().get("data", {}).get("uploadId")
        workload_name = "multipart-concurrent-parts" if concurrent_parts else "multipart-heavy"
        if not upload_id:
            self.add_validation(workload_name, False, f"init failed status={init.metric.status}", {"initStatus": init.metric.status})
            return

        part_count = (size + part_size - 1) // part_size

        def upload_part(part_number: int) -> tuple[Metric, int]:
            start = (part_number - 1) * part_size
            part = payload[start : min(size, start + part_size)]
            response = self.request(
                "PUT",
                self.object_url("public", key, f"?uploadId={upload_id}&partNumber={part_number}"),
                headers=headers,
                body=part,
                timeout=60,
            )
            return response.metric, len(part)

        if concurrent_parts:
            with ThreadPoolExecutor(max_workers=min(part_count, self.concurrency)) as executor:
                for future in as_completed([executor.submit(upload_part, p) for p in range(1, part_count + 1)]):
                    metric, uploaded = future.result()
                    self.metrics.append(metric)
                    self.uploaded += uploaded
        else:
            for p in range(1, part_count + 1):
                metric, uploaded = upload_part(p)
                self.metrics.append(metric)
                self.uploaded += uploaded

        complete = self.add(self.request("POST", self.object_url("public", key, f"?uploadId={upload_id}&complete=1"), headers=headers, timeout=60))
        range_start = 1024
        range_end = 65535
        range_read = self.add(self.request("GET", self.object_url("public", key), headers={"Range": f"bytes={range_start}-{range_end}"}))
        full = self.add(self.request("GET", self.object_url("public", key), timeout=60))
        self.downloaded += len(full.content)
        full_digest = self.sha256_hex(full.content) if full.content else ""
        passed = complete.metric.status == 200 and range_read.metric.status == 206 and range_read.content == payload[range_start : range_end + 1] and full.metric.status == 200 and full_digest == digest
        self.add_validation(
            workload_name,
            passed,
            f"complete={complete.metric.status} range={range_read.metric.status} full={full.metric.status} fullSha={full_digest}",
            {"completeStatus": complete.metric.status, "rangeStatus": range_read.metric.status, "fullStatus": full.metric.status, "downloadedBytes": len(full.content)},
        )

    def run_range_read_heavy(self) -> None:
        size = max(self.multipart_file_size_mb, 8) * 1024 * 1024
        key = "e2e/stress/range-heavy.bin"
        payload = self.random_bytes(size, 11)
        self.add(self.request("PUT", self.object_url("public", key), headers=self.write_headers("public", key), body=payload, timeout=60))

        def worker(worker_id: int) -> tuple[list[Metric], int, int]:
            metrics: list[Metric] = []
            downloaded = 0
            rng = random.Random(worker_id * 997)
            validation_failures = 0
            sampled = 0
            for i in range(self.requests_per_worker):
                start = rng.randrange(0, size - 4096)
                end = min(size - 1, start + rng.randrange(512, 65536))
                response = self.request("GET", self.object_url("public", key), headers={"Range": f"bytes={start}-{end}"})
                metrics.append(response.metric)
                downloaded += len(response.content)
                if i < 3:
                    sampled += 1
                    if response.metric.status != 206 or response.content != payload[start : end + 1]:
                        validation_failures += 1
            self.add_validation(
                f"range-read-heavy-worker-{worker_id}",
                validation_failures == 0,
                f"sampled={sampled} failures={validation_failures}",
                {"sampled": sampled, "failures": validation_failures},
            )
            return metrics, 0, downloaded

        self.run_parallel_workers(worker)

    def run_private_read_sign_heavy(self) -> None:
        key = "e2e/stress/private-heavy.txt"
        payload = b"private-heavy-content"
        self.add(self.request("PUT", self.object_url("private", key), headers=self.write_headers("private", key), body=payload))

        def worker(worker_id: int) -> tuple[list[Metric], int, int]:
            metrics: list[Metric] = []
            validation_failures = 0
            for i in range(1, self.requests_per_worker + 1):
                expires = int(time.time()) + 300
                sign = generate_private_read_sign(secret=DEFAULT_STORAGE_TOKEN_SECRET, bucket="private", key=key, expires=expires)
                expected_reject = i % 5 == 0
                used_expires = expires + 1 if expected_reject else expires
                suffix = f"?expires={used_expires}&sign={quote(sign, safe='')}"
                response = self.request("GET", self.object_url("private", key, suffix), expected_reject=expected_reject)
                metrics.append(response.metric)
                if expected_reject:
                    if response.metric.status != 401:
                        validation_failures += 1
                elif response.metric.status != 200 or response.content != payload:
                    validation_failures += 1
            self.add_validation(
                f"private-read-sign-heavy-worker-{worker_id}",
                validation_failures == 0,
                f"requests={self.requests_per_worker} failures={validation_failures}",
                {"requests": self.requests_per_worker, "failures": validation_failures},
            )
            return metrics, 0, 0

        self.run_parallel_workers(worker)

    def run_gc_with_residue(self) -> None:
        key = "e2e/stress/gc-residue.bin"
        size = 2 * 1024 * 1024
        payload = self.random_bytes(size, 9)
        digest = self.sha256_hex(payload)
        headers = self.write_headers("public", key)
        init = self.add(self.request("POST", self.object_url("public", key, f"?uploads=1&totalSize={size}&fileHash={digest}"), headers=headers))
        upload_id = init.json().get("data", {}).get("uploadId")
        if not upload_id:
            self.add_validation("gc-with-residue-cleanup", False, f"init failed status={init.metric.status}", {"initStatus": init.metric.status})
            return
        self.add(self.request("PUT", self.object_url("public", key, f"?uploadId={upload_id}&partNumber=1"), headers=headers, body=payload[: 1024 * 1024]))
        part_hash_rows = query(self.pg, STORAGE_DB, f"SELECT part_hash FROM multipart_upload_part WHERE upload_id = '{self.sql(upload_id)}';")
        part_hash = part_hash_rows[0] if part_hash_rows else ""
        part_path = self.storage_base / "parts" / part_hash[:2] / part_hash[2:4] / part_hash if part_hash else Path("")
        part_file_exists_before = part_path.exists() if part_hash else False
        exec_sql(self.pg, STORAGE_DB, f"UPDATE multipart_upload SET expires_at = NOW() - INTERVAL '10 minutes' WHERE upload_id = '{self.sql(upload_id)}';")
        gc = self.add(self.request("POST", f"{self.base_url}/api/storage/admin/gc", headers=self.admin_headers()))
        gc_data = gc.json().get("data", {})
        expired_uploads = int(gc_data.get("expiredUploads", 0) or 0)
        deleted_part_files = int(gc_data.get("deletedPartFiles", 0) or 0)
        upload_rows = self.db_scalar_int(f"SELECT COUNT(1) FROM multipart_upload WHERE upload_id = '{self.sql(upload_id)}';")
        part_rows = self.db_scalar_int(f"SELECT COUNT(1) FROM multipart_upload_part WHERE upload_id = '{self.sql(upload_id)}';")
        part_file_exists_after = part_path.exists() if part_hash else False
        passed = (
            bool(part_hash)
            and part_file_exists_before
            and gc.metric.status == 200
            and gc.json().get("code") == 0
            and expired_uploads >= 1
            and deleted_part_files >= 1
            and upload_rows == 0
            and part_rows == 0
            and not part_file_exists_after
        )
        self.add_validation(
            "gc-with-residue-cleanup",
            passed,
            f"expiredUploads={expired_uploads}, deletedPartFiles={deleted_part_files}, uploadRowsAfter={upload_rows}, partRowsAfter={part_rows}, partFileExistsAfter={part_file_exists_after}",
            {
                "gcStatus": gc.metric.status,
                "expiredUploads": expired_uploads,
                "deletedPartFiles": deleted_part_files,
                "uploadRowsAfter": upload_rows,
                "partRowsAfter": part_rows,
                "partFileExistsAfter": int(part_file_exists_after),
                "partFileExistsBefore": int(part_file_exists_before),
                "uploadId": upload_id,
                "partHash": part_hash,
            },
        )
    def build_report(self, started: float, finished: float, started_at: str, finished_at: str) -> dict:
        latencies = [m.lat for m in self.metrics]
        total = len(self.metrics)
        success = sum(1 for m in self.metrics if 200 <= m.status < 400)
        expected_rejects = sum(1 for m in self.metrics if m.expected_reject and 400 <= m.status < 500)
        distribution: dict[str, int] = {}
        for metric in self.metrics:
            distribution[str(metric.status)] = distribution.get(str(metric.status), 0) + 1

        def percentile(p: float) -> float:
            if not latencies:
                return 0.0
            ordered = sorted(latencies)
            index = min(len(ordered) - 1, int((len(ordered) - 1) * p))
            return ordered[index]

        validation_failures = sum(1 for validation in self.validations if not validation.passed)
        unexpected_failed = max(0, total - success - expected_rejects) + validation_failures
        return {
            "workload": self.workload,
            "totalRequests": total,
            "success": success,
            "failed": total - success,
            "expectedRejects": expected_rejects,
            "validationFailures": validation_failures,
            "unexpectedFailed": unexpected_failed,
            "statusCodeDistribution": distribution,
            "avgMs": round(statistics.fmean(latencies), 2) if latencies else 0.0,
            "p50Ms": round(percentile(0.50), 2),
            "p95Ms": round(percentile(0.95), 2),
            "p99Ms": round(percentile(0.99), 2),
            "throughputReqPerSec": round(total / max(1.0, finished - started), 2),
            "totalBytesUploaded": self.uploaded,
            "totalBytesDownloaded": self.downloaded,
            "startedAt": started_at,
            "finishedAt": finished_at,
            "parameters": {
                "workload": self.workload,
                "concurrency": self.concurrency,
                "requestsPerWorker": self.requests_per_worker,
                "fileSizeKb": self.file_size_kb,
                "multipartFileSizeMb": self.multipart_file_size_mb,
                "partSizeMb": self.part_size_mb,
                "durationSeconds": self.duration_seconds,
            },
            "validations": [asdict(validation) for validation in self.validations],
            "metrics": [asdict(m) for m in self.metrics],
        }

    def write_report(self, report: dict) -> None:
        (self.report_dir / "stress-report.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
        lines = [
            f"workload={report['workload']}",
            f"totalRequests={report['totalRequests']} success={report['success']} failed={report['failed']}",
            f"unexpectedFailed={report['unexpectedFailed']} expectedRejects={report['expectedRejects']} validationFailures={report['validationFailures']}",
            f"avgMs={report['avgMs']} p50Ms={report['p50Ms']} p95Ms={report['p95Ms']} p99Ms={report['p99Ms']}",
            f"throughputReqPerSec={report['throughputReqPerSec']}",
            "statusCodeDistribution=" + json.dumps(report["statusCodeDistribution"], separators=(",", ":")),
            "validations=" + json.dumps(report["validations"], separators=(",", ":")),
            "parameters=" + json.dumps(report["parameters"], separators=(",", ":")),
        ]
        (self.report_dir / "stress-report.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser(description="Run OSS stress e2e workloads.")
    parser.add_argument("--backend-dir", default=".")
    parser.add_argument("--base-url", default="http://localhost:18080")
    parser.add_argument("--workload", default="all")
    parser.add_argument("--concurrency", type=int, default=10)
    parser.add_argument("--requests-per-worker", type=int, default=20)
    parser.add_argument("--file-size-kb", type=int, default=64)
    parser.add_argument("--multipart-file-size-mb", type=int, default=32)
    parser.add_argument("--part-size-mb", type=int, default=1)
    parser.add_argument("--duration-seconds", type=int, default=30)
    parser.add_argument("--pg-host", default="localhost")
    parser.add_argument("--pg-port", type=int, default=5432)
    parser.add_argument("--pg-user", default="postgres")
    parser.add_argument("--pg-password", default="")
    args = parser.parse_args()

    runner = OssStressRunner(
        backend_dir=Path(args.backend_dir).resolve(),
        base_url=args.base_url,
        pg=PgConfig(args.pg_host, args.pg_port, args.pg_user, args.pg_password),
        workload=args.workload,
        concurrency=args.concurrency,
        requests_per_worker=args.requests_per_worker,
        file_size_kb=args.file_size_kb,
        multipart_file_size_mb=args.multipart_file_size_mb,
        part_size_mb=args.part_size_mb,
        duration_seconds=args.duration_seconds,
    )
    return runner.run()


if __name__ == "__main__":
    raise SystemExit(main())
