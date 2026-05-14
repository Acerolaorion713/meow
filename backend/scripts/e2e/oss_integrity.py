from __future__ import annotations

import argparse
import hashlib
import json
import re
import time
from dataclasses import asdict, dataclass, field
from pathlib import Path
from typing import Any

from e2e_db import PgConfig, STORAGE_DB, query


_SHA256_RE = re.compile(r"^[a-f0-9]{64}$")


@dataclass
class IntegrityReport:
    stage: str
    checkedObjectMetaRows: int = 0
    missingPhysicalPaths: int = 0
    hashMismatches: int = 0
    sizeMismatches: int = 0
    unsafePhysicalPaths: int = 0
    orphanObjectFiles: int = 0
    orphanManifestFiles: int = 0
    orphanPartFiles: int = 0
    passed: bool = False
    details: list[str] = field(default_factory=list)


class OssIntegrityRunner:
    def __init__(self, *, backend_dir: Path, pg: PgConfig, stage: str) -> None:
        self.backend_dir = backend_dir
        self.pg = pg
        self.stage = stage
        self.storage_base = (backend_dir / "target/e2e-storage").resolve()
        self.parts_path = (self.storage_base / "parts").resolve()
        self.manifest_path = (self.storage_base / "manifest").resolve()
        self.report_dir = backend_dir / "target/e2e-reports"
        self.report = IntegrityReport(stage=stage)

    def run(self) -> int:
        self.report_dir.mkdir(parents=True, exist_ok=True)
        self.storage_base.mkdir(parents=True, exist_ok=True)
        rows = self._object_meta_rows()
        self.report.checkedObjectMetaRows = len(rows)

        for row in rows:
            self._check_object_meta_row(row)

        self._check_orphan_object_files()
        self._check_orphan_manifest_files()
        self._check_orphan_part_files()

        strict_orphans = "after-gc" in self.stage or "after-stress" in self.stage
        self.report.passed = (
            self.report.missingPhysicalPaths == 0
            and self.report.hashMismatches == 0
            and self.report.sizeMismatches == 0
            and self.report.unsafePhysicalPaths == 0
            and self.report.orphanObjectFiles == 0
            and (not strict_orphans or self.report.orphanManifestFiles == 0)
            and (not strict_orphans or self.report.orphanPartFiles == 0)
        )
        if not strict_orphans and (self.report.orphanManifestFiles or self.report.orphanPartFiles):
            self.report.details.append(
                "orphan manifest/part files are reported but not fatal for this stage; run after-gc/after-stress for strict cleanup assertions"
            )
        self._write_report()
        print(f"{'PASS' if self.report.passed else 'FAIL'} - integrity {self.stage}")
        return 0 if self.report.passed else 1

    def _object_meta_rows(self) -> list[dict[str, str]]:
        rows = query(
            self.pg,
            STORAGE_DB,
            """
            SELECT bucket_name, object_key, physical_path, file_hash, storage_type, size
            FROM object_meta
            WHERE object_key LIKE 'e2e/%'
            ORDER BY bucket_name, object_key;
            """,
            separator="\t",
        )
        result: list[dict[str, str]] = []
        for row in rows:
            cols = row.split("\t")
            if len(cols) != 6:
                self.report.details.append(f"malformed object_meta row: {row}")
                self.report.hashMismatches += 1
                continue
            result.append(
                {
                    "bucket": cols[0],
                    "key": cols[1],
                    "physicalPath": cols[2],
                    "fileHash": cols[3],
                    "storageType": cols[4],
                    "size": cols[5],
                }
            )
        return result

    def _check_object_meta_row(self, row: dict[str, str]) -> None:
        label = f"{row['bucket']}/{row['key']}"
        physical = Path(row["physicalPath"]).resolve()
        if not self._is_under_storage(physical):
            self.report.unsafePhysicalPaths += 1
            self.report.details.append(f"unsafe physical_path for {label}: {physical}")
            return
        if not physical.exists():
            self.report.missingPhysicalPaths += 1
            self.report.details.append(f"missing physical_path for {label}: {physical}")
            return

        storage_type = row["storageType"]
        expected_hash = row["fileHash"]
        expected_size = int(row["size"])
        if storage_type == "file":
            self._check_file_object(label, physical, expected_hash, expected_size)
        elif storage_type == "manifest":
            self._check_manifest_object(label, physical, expected_hash, expected_size)
        else:
            self.report.hashMismatches += 1
            self.report.details.append(f"unknown storage_type for {label}: {storage_type}")

    def _check_file_object(self, label: str, path: Path, expected_hash: str, expected_size: int) -> None:
        actual_hash = self._sha256_file(path)
        actual_size = path.stat().st_size
        if actual_hash != expected_hash:
            self.report.hashMismatches += 1
            self.report.details.append(f"file hash mismatch for {label}: expected={expected_hash} actual={actual_hash}")
        if actual_size != expected_size:
            self.report.sizeMismatches += 1
            self.report.details.append(f"file size mismatch for {label}: expected={expected_size} actual={actual_size}")

    def _check_manifest_object(self, label: str, path: Path, expected_hash: str, expected_size: int) -> None:
        try:
            manifest = json.loads(path.read_text(encoding="utf-8"))
        except Exception as exc:
            self.report.hashMismatches += 1
            self.report.details.append(f"manifest read failed for {label}: {exc}")
            return

        if manifest.get("fileHash") != expected_hash:
            self.report.hashMismatches += 1
            self.report.details.append(f"manifest fileHash mismatch for {label}: expected={expected_hash} actual={manifest.get('fileHash')}")
        if int(manifest.get("totalSize", -1)) != expected_size:
            self.report.sizeMismatches += 1
            self.report.details.append(f"manifest totalSize mismatch for {label}: expected={expected_size} actual={manifest.get('totalSize')}")

        object_part_rows = self._object_part_rows(expected_hash)
        if not object_part_rows:
            self.report.missingPhysicalPaths += 1
            self.report.details.append(f"manifest object_part rows missing for {label}: {expected_hash}")
            return
        part_numbers = [int(row["partNumber"]) for row in object_part_rows]
        expected_numbers = list(range(1, len(object_part_rows) + 1))
        if part_numbers != expected_numbers:
            self.report.hashMismatches += 1
            self.report.details.append(f"object_part numbers are not contiguous for {label}: {part_numbers}")

        for part in object_part_rows:
            part_hash = part["partHash"]
            part_path = self._part_file_path(part_hash)
            if not part_path.exists():
                self.report.missingPhysicalPaths += 1
                self.report.details.append(f"missing part file for {label}: partHash={part_hash}")
                continue
            actual_hash = self._sha256_file(part_path)
            actual_size = part_path.stat().st_size
            if actual_hash != part_hash:
                self.report.hashMismatches += 1
                self.report.details.append(f"part hash mismatch for {label}: expected={part_hash} actual={actual_hash}")
            if actual_size != int(part["size"]):
                self.report.sizeMismatches += 1
                self.report.details.append(f"part size mismatch for {label}: partHash={part_hash} expected={part['size']} actual={actual_size}")

    def _object_part_rows(self, file_hash: str) -> list[dict[str, str]]:
        rows = query(
            self.pg,
            STORAGE_DB,
            f"""
            SELECT part_number, part_hash, size
            FROM object_part
            WHERE file_hash = '{self._sql(file_hash)}'
            ORDER BY part_number;
            """,
            separator="\t",
        )
        result = []
        for row in rows:
            cols = row.split("\t")
            if len(cols) == 3:
                result.append({"partNumber": cols[0], "partHash": cols[1], "size": cols[2]})
        return result

    def _check_orphan_object_files(self) -> None:
        referenced = set(
            query(
                self.pg,
                STORAGE_DB,
                "SELECT DISTINCT file_hash FROM object_meta WHERE storage_type='file' AND object_key LIKE 'e2e/%';",
            )
        )
        count = 0
        for file in self._walk_regular_files(self.storage_base):
            if self._is_under(file, self.parts_path) or self._is_under(file, self.manifest_path):
                continue
            name = file.name
            if _SHA256_RE.fullmatch(name) and name not in referenced:
                count += 1
                self.report.details.append(f"orphan object file: {file}")
        self.report.orphanObjectFiles = count

    def _check_orphan_manifest_files(self) -> None:
        referenced = set(
            query(
                self.pg,
                STORAGE_DB,
                "SELECT DISTINCT file_hash FROM object_meta WHERE storage_type='manifest' AND object_key LIKE 'e2e/%';",
            )
        )
        count = 0
        for file in self._walk_regular_files(self.manifest_path):
            if file.suffix != ".json":
                continue
            name = file.stem
            if _SHA256_RE.fullmatch(name) and name not in referenced:
                count += 1
                self.report.details.append(f"orphan manifest file: {file}")
        self.report.orphanManifestFiles = count

    def _check_orphan_part_files(self) -> None:
        referenced = set(query(self.pg, STORAGE_DB, "SELECT DISTINCT part_hash FROM multipart_upload_part;"))
        referenced.update(query(self.pg, STORAGE_DB, "SELECT DISTINCT part_hash FROM object_part;"))
        count = 0
        for file in self._walk_regular_files(self.parts_path):
            name = file.name
            if _SHA256_RE.fullmatch(name) and name not in referenced:
                count += 1
                self.report.details.append(f"orphan part file: {file}")
        self.report.orphanPartFiles = count

    def _part_file_path(self, part_hash: str) -> Path:
        return self.parts_path / part_hash[:2] / part_hash[2:4] / part_hash

    def _is_under_storage(self, path: Path) -> bool:
        return self._is_under(path, self.storage_base)

    @staticmethod
    def _is_under(path: Path, parent: Path) -> bool:
        try:
            path.resolve().relative_to(parent.resolve())
            return True
        except ValueError:
            return False

    @staticmethod
    def _walk_regular_files(root: Path) -> list[Path]:
        if not root.exists():
            return []
        return [path for path in root.rglob("*") if path.is_file()]

    @staticmethod
    def _sha256_file(path: Path) -> str:
        digest = hashlib.sha256()
        with path.open("rb") as handle:
            for chunk in iter(lambda: handle.read(1024 * 1024), b""):
                digest.update(chunk)
        return digest.hexdigest()

    @staticmethod
    def _sql(value: str) -> str:
        return value.replace("'", "''")

    def _write_report(self) -> None:
        data: dict[str, Any] = asdict(self.report)
        data["generatedAt"] = time.strftime("%Y-%m-%dT%H:%M:%S%z")
        safe_stage = re.sub(r"[^A-Za-z0-9_.-]+", "-", self.stage)
        (self.report_dir / f"integrity-report-{safe_stage}.json").write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        lines = [
            f"stage={self.report.stage}",
            f"passed={self.report.passed}",
            f"checkedObjectMetaRows={self.report.checkedObjectMetaRows}",
            f"missingPhysicalPaths={self.report.missingPhysicalPaths}",
            f"hashMismatches={self.report.hashMismatches}",
            f"sizeMismatches={self.report.sizeMismatches}",
            f"unsafePhysicalPaths={self.report.unsafePhysicalPaths}",
            f"orphanObjectFiles={self.report.orphanObjectFiles}",
            f"orphanManifestFiles={self.report.orphanManifestFiles}",
            f"orphanPartFiles={self.report.orphanPartFiles}",
            "details=" + json.dumps(self.report.details, ensure_ascii=False, separators=(",", ":")),
        ]
        (self.report_dir / f"integrity-report-{safe_stage}.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser(description="Run OSS filesystem/database integrity checks.")
    parser.add_argument("--backend-dir", default=".")
    parser.add_argument("--stage", default="manual")
    parser.add_argument("--pg-host", default="localhost")
    parser.add_argument("--pg-port", type=int, default=5432)
    parser.add_argument("--pg-user", default="postgres")
    parser.add_argument("--pg-password", default="")
    args = parser.parse_args()
    return OssIntegrityRunner(
        backend_dir=Path(args.backend_dir).resolve(),
        pg=PgConfig(args.pg_host, args.pg_port, args.pg_user, args.pg_password),
        stage=args.stage,
    ).run()


if __name__ == "__main__":
    raise SystemExit(main())
