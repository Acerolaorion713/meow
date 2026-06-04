from __future__ import annotations

import hashlib
import json
import time
import uuid
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

import requests


@dataclass
class AdminReviewApiE2eRunner:
    backend_dir: Path
    base_url: str
    reports_dir: Path
    verbose: bool = False

    def __post_init__(self) -> None:
        self.session = requests.Session()
        self.step_records: list[dict[str, Any]] = []
        self.failures: list[dict[str, Any]] = []

    def run(self) -> int:
        started_at = self._now()
        started = time.time()
        status = "passed"
        try:
            self._run()
        except Exception as exc:
            status = "failed"
            self.failures.append({"message": str(exc)})
            self._record("failure", ok=False, assertion=str(exc))
        finally:
            report = {
                "suite": "admin_review_api_e2e",
                "status": status,
                "steps": len(self.step_records),
                "failedSteps": sum(1 for step in self.step_records if not step.get("ok", True)),
                "startedAt": started_at,
                "finishedAt": self._now(),
                "durationSeconds": round(time.time() - started, 3),
                "baseUrl": self.base_url,
                "failures": self.failures,
                "stepRecords": self.step_records,
            }
            self.reports_dir.mkdir(parents=True, exist_ok=True)
            (self.reports_dir / "admin-review-api-e2e-report.json").write_text(
                json.dumps(report, indent=2, ensure_ascii=False),
                encoding="utf-8",
            )
        return 0 if status == "passed" else 1

    def _run(self) -> None:
        unique = f"admin-review-e2e-{int(time.time())}-{uuid.uuid4().hex[:8]}"
        admin = self._login("admin-review-e2e-admin", "e2e12345")
        creator = self._register_login(f"review_creator_{uuid.uuid4().hex[:8]}")
        community = self._ok("POST", "/api/communities", token=admin["token"], json_body={
            "name": f"Admin Review {unique}",
            "slug": unique,
            "description": "Admin review e2e",
        })["data"]

        approved_tutorial = self._create_ready_review_target(creator, int(community["id"]), f"Approved {unique}")

        overview = self._ok("GET", "/api/admin/reviews/overview", token=admin["token"])["data"]
        self._assert(overview["pendingCount"] >= 1, "overview should include pending review count")

        pending_list = self._ok("GET", "/api/admin/reviews", token=admin["token"], params={"reviewStatus": "PENDING_REVIEW", "keyword": unique})["data"]
        self._find_by_id(pending_list["items"], approved_tutorial["tutorialId"])

        detail = self._ok("GET", f"/api/admin/reviews/{approved_tutorial['tutorialId']}", token=admin["token"])["data"]
        self._assert(detail["tutorial"]["id"] == approved_tutorial["tutorialId"], "detail should return tutorial id")
        self._assert(bool(detail["tutorial"].get("createdAt")), "detail tutorial should include createdAt")
        self._assert(bool(detail["tutorial"].get("updatedAt")), "detail tutorial should include updatedAt")
        self._assert("content" not in detail["source"], "detail source should not expose markdown body")
        self._assert("?expires=" in detail["source"]["url"] and "&sign=" in detail["source"]["url"], "private source URL should be signed")
        self._assert(detail["video"]["playbackUrl"].startswith("/file/public/"), "public playback URL should be raw")
        self._assert(detail["structureCheck"]["steps"]["total"] >= 1, "detail should include structure check")

        structure = self._ok("GET", f"/api/admin/reviews/{approved_tutorial['tutorialId']}/structure-check", token=admin["token"])["data"]
        self._assert(structure["markdown"]["status"] == "SUCCESS", "structure-check should succeed for valid markdown")

        records = self._ok("GET", f"/api/admin/reviews/{approved_tutorial['tutorialId']}/records", token=admin["token"])["data"]
        self._assert(any(record["action"] == "SUBMIT" for record in records), "records should include SUBMIT")

        approved = self._ok("POST", f"/api/tutorials/{approved_tutorial['tutorialId']}/review/approve", token=admin["token"])["data"]
        self._assert(approved["id"] == approved_tutorial["tutorialId"] and approved["reviewStatus"] == "APPROVED", "approve should publish tutorial")
        approved_records = self._ok("GET", f"/api/admin/reviews/{approved_tutorial['tutorialId']}/records", token=admin["token"])["data"]
        self._assert(any(record["action"] == "APPROVE" for record in approved_records), "records should include APPROVE")
        approved_list = self._ok("GET", "/api/admin/reviews", token=admin["token"], params={"reviewStatus": "APPROVED", "keyword": unique})["data"]
        self._find_by_id(approved_list["items"], approved_tutorial["tutorialId"])

        forbidden = self._request("GET", "/api/admin/reviews", token=creator["token"])
        self._expect_error(forbidden, 403, 40300, "non-admin should be forbidden")
        invalid = self._request("GET", "/api/admin/reviews", token="invalid-token")
        self._assert(invalid.status_code == 401, "invalid token should be unauthorized")
        self._record_response("GET", "/api/admin/reviews invalid token", invalid, ok=invalid.status_code == 401, assertion="invalid token should be 401")

        rejected_tutorial = self._create_ready_review_target(creator, int(community["id"]), f"Rejected {unique}")
        rejected = self._ok(
            "POST",
            f"/api/tutorials/{rejected_tutorial['tutorialId']}/review/reject",
            token=admin["token"],
            json_body={"reason": "needs changes"},
        )["data"]
        self._assert(rejected["reviewStatus"] == "REJECTED" and rejected["rejectedReason"], "reject should return rejectedReason")
        rejected_records = self._ok("GET", f"/api/admin/reviews/{rejected_tutorial['tutorialId']}/records", token=admin["token"])["data"]
        self._assert(any(record["action"] == "REJECT" for record in rejected_records), "records should include REJECT")
        rejected_list = self._ok("GET", "/api/admin/reviews", token=admin["token"], params={"reviewStatus": "REJECTED", "keyword": unique})["data"]
        self._find_by_id(rejected_list["items"], rejected_tutorial["tutorialId"])

    def _create_ready_review_target(self, creator: dict[str, Any], community_id: int, title: str) -> dict[str, int]:
        created = self._ok("POST", "/api/tutorials", token=creator["token"], json_body={
            "communityId": community_id,
            "title": title,
            "summary": "Admin review e2e tutorial",
        })["data"]
        tutorial_id = int(created["id"])
        video_id = int(created["primaryVideo"]["id"])
        source = "---\n00:00:00.000 - 00:00:01.000\n>- Intro <-\n---\n## Step 1\nDo it."
        self._ok("PUT", f"/api/me/tutorials/{tutorial_id}/source", token=creator["token"], json_body={"content": source})
        self._ok("POST", f"/api/me/tutorials/{tutorial_id}/source/validate", token=creator["token"], json_body={"content": source})
        self._upload_resource(creator, "VIDEO", "VIDEO", video_id, "upload_source_video", "source.mp4", b"admin review video", "video/mp4")
        self._ok("POST", f"/api/me/tutorials/{tutorial_id}/videos/{video_id}/transcode", token=creator["token"])
        self._ok("POST", f"/api/tutorials/{tutorial_id}/submit-review", token=creator["token"])
        return {"tutorialId": tutorial_id, "videoId": video_id}

    def _register_login(self, username: str) -> dict[str, Any]:
        password = "123456"
        self._ok("POST", "/api/auth/register", json_body={"username": username, "nickname": username, "email": f"{username}@example.com", "password": password})
        return self._login(username, password)

    def _login(self, username: str, password: str) -> dict[str, Any]:
        data = self._ok("POST", "/api/auth/login", json_body={"account": username, "password": password})["data"]
        user = data["user"]
        return {"id": int(user["id"]), "username": username, "token": data["accessToken"], "role": user["role"]}

    def _upload_resource(self, user: dict[str, Any], resource_type: str, owner_type: str, owner_id: int, purpose: str, file_name: str, body: bytes, content_type: str) -> dict[str, Any]:
        request = {
            "resourceType": resource_type,
            "ownerType": owner_type,
            "ownerId": owner_id,
            "purpose": purpose,
            "fileName": file_name,
            "contentType": content_type,
            "sizeBytes": len(body),
            "sha256": self._sha(body),
        }
        created = self._ok("POST", "/api/resources/upload-sessions", token=user["token"], json_body=request)["data"]
        put = self.session.put(self.base_url + created["url"], data=body, headers={"Authorization": f"Bearer {created['writeToken']}", "Content-Type": content_type}, timeout=30)
        self._assert(put.status_code in (200, 201, 204), f"PUT {created['url']} failed: {put.status_code} {put.text[:200]}")
        self._record("PUT upload object", method="PUT", path=created["url"], status=put.status_code, assertion=f"{purpose} object uploaded")
        return self._ok("POST", f"/api/resources/upload-sessions/{created['uploadSessionId']}/complete", token=user["token"], json_body={"sizeBytes": len(body), "sha256": self._sha(body)})["data"]

    def _request(self, method: str, path: str, token: str | None = None, json_body: Any | None = None, params: dict[str, Any] | None = None) -> requests.Response:
        headers = {}
        if token is not None:
            headers["Authorization"] = f"Bearer {token}"
        return self.session.request(method, self.base_url + path, headers=headers, json=json_body, params=params, timeout=30)

    def _ok(self, method: str, path: str, token: str | None = None, json_body: Any | None = None, params: dict[str, Any] | None = None) -> dict[str, Any]:
        response = self._request(method, path, token, json_body, params)
        ok = 200 <= response.status_code < 300
        self._record_response(method, path, response, ok=ok, assertion="2xx response")
        self._assert(ok, f"{method} {path} failed: {response.status_code} {response.text[:500]}")
        return response.json()

    def _expect_error(self, response: requests.Response, http_status: int, code: int, assertion: str) -> None:
        body = self._json(response)
        ok = response.status_code == http_status and isinstance(body, dict) and body.get("code") == code
        self._record_response(response.request.method, response.request.path_url, response, ok=ok, assertion=assertion)
        self._assert(ok, f"{assertion}: got HTTP {response.status_code}, body {response.text[:500]}")

    def _record_response(self, method: str, path: str, response: requests.Response, ok: bool = True, assertion: str | None = None) -> None:
        body = self._json(response)
        entry = {"name": f"{method} {path}", "ok": ok, "method": method, "path": path, "status": response.status_code, "code": body.get("code") if isinstance(body, dict) else None}
        if assertion:
            entry["assertion"] = assertion
        if not ok:
            entry["responseBody"] = response.text[:2000]
            self.failures.append(entry.copy())
        self.step_records.append(entry)
        if self.verbose:
            print(json.dumps(entry, ensure_ascii=False))

    def _record(self, name: str, ok: bool = True, **fields: Any) -> None:
        entry = {"name": name, "ok": ok, **fields}
        if not ok:
            self.failures.append(entry.copy())
        self.step_records.append(entry)
        if self.verbose:
            print(json.dumps(entry, ensure_ascii=False))

    def _assert(self, condition: bool, message: str) -> None:
        if not condition:
            raise AssertionError(message)

    def _find_by_id(self, items: list[dict[str, Any]], item_id: int) -> dict[str, Any]:
        for item in items:
            if int(item.get("id", -1)) == item_id:
                return item
        raise AssertionError(f"Could not find item id {item_id}")

    @staticmethod
    def _json(response: requests.Response) -> Any:
        try:
            return response.json()
        except ValueError:
            return None

    @staticmethod
    def _sha(body: bytes) -> str:
        return hashlib.sha256(body).hexdigest()

    @staticmethod
    def _now() -> str:
        return datetime.now(timezone.utc).isoformat()
