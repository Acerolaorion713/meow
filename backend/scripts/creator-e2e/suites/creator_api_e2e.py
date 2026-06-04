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
class CreatorApiE2eRunner:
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
            finished_at = self._now()
            failed_steps = sum(1 for step in self.step_records if not step.get("ok", True))
            report = {
                "suite": "creator_api_e2e",
                "status": status,
                "steps": len(self.step_records),
                "failedSteps": failed_steps,
                "startedAt": started_at,
                "finishedAt": finished_at,
                "durationSeconds": round(time.time() - started, 3),
                "baseUrl": self.base_url,
                "failures": self.failures,
                "stepRecords": self.step_records,
            }
            self.reports_dir.mkdir(parents=True, exist_ok=True)
            (self.reports_dir / "creator-api-e2e-report.json").write_text(
                json.dumps(report, indent=2, ensure_ascii=False),
                encoding="utf-8",
            )
        return 0 if status == "passed" else 1

    def _run(self) -> None:
        unique = f"creator-e2e-{int(time.time())}-{uuid.uuid4().hex[:8]}"
        admin = self._login("creator-e2e-admin", "e2e12345")
        self._assert(admin["role"] == "ADMIN", "bootstrap login should return ADMIN role")
        creator = self._register_login(f"creator_user_{uuid.uuid4().hex[:8]}")

        forbidden = self._request(
            "POST",
            "/api/communities",
            token=creator["token"],
            json_body={"name": f"Denied {unique}", "slug": f"denied-{unique}", "description": "Creator e2e"},
        )
        self._expect_error(forbidden, 403, 40300, "non-admin creator cannot create community")

        community = self._ok(
            "POST",
            "/api/communities",
            token=admin["token"],
            json_body={"name": f"Creator E2E {unique}", "slug": unique, "description": "Creator authoring e2e"},
        )["data"]
        community_id = int(community["id"])

        missing_summary = self._request(
            "POST",
            "/api/tutorials",
            token=creator["token"],
            json_body={"communityId": community_id, "title": f"Creator Tutorial {unique}"},
        )
        self._expect_error(missing_summary, 400, 40002, "create tutorial without summary should be rejected")

        created = self._ok(
            "POST",
            "/api/tutorials",
            token=creator["token"],
            json_body={"communityId": community_id, "title": f"Creator Tutorial {unique}", "summary": "Black-box authoring flow"},
        )["data"]
        tutorial_id = int(created["id"])
        video_id = int(created["primaryVideo"]["id"])
        self._assert(created["status"] == "DRAFT" and created["reviewStatus"] == "DRAFT", "draft starts editable")
        self._assert(created["primaryVideo"]["status"] == "CREATED", "primary video starts CREATED")

        not_ready = self._request("GET", f"/api/me/tutorials/{tutorial_id}/preview-workspace", token=creator["token"])
        self._expect_error(not_ready, 409, 40936, "preview before transcode should require READY video")

        empty_source = self._ok("GET", f"/api/me/tutorials/{tutorial_id}/source", token=creator["token"])["data"]
        self._assert(empty_source["content"] == "", "new draft source should return empty content")
        self._assert(empty_source["sha256"] is None, "new draft source sha256 should be null")

        source = (
            "---\n"
            "00:00:00.000 - 00:00:01.000\n"
            ">- Create the thing <-\n"
            "---\n"
            "## Step 1\n"
            "Create the thing.\n\n"
            "---\n"
            "00:00:01.000 - 00:00:02.000\n"
            ">- Ship it <-\n"
            "---\n"
            "## Step 2\n"
            "Ship it."
        )
        put_source = self._ok("PUT", f"/api/me/tutorials/{tutorial_id}/source", token=creator["token"], json_body={"content": source})["data"]
        self._assert(put_source["content"] == source, "PUT source should echo stored content")
        self._assert(put_source["sha256"], "PUT source should return sha256")
        get_source = self._ok("GET", f"/api/me/tutorials/{tutorial_id}/source", token=creator["token"])["data"]
        self._assert(get_source["content"] == source, "GET source should return stored content")
        self._assert(get_source["sha256"], "GET source should return sha256")

        validated = self._ok("POST", f"/api/me/tutorials/{tutorial_id}/source/validate", token=creator["token"], json_body={"content": source})["data"]
        self._assert(validated["valid"] is True, "valid source should pass before video READY")
        self._assert(not validated["errors"], "valid source should have no errors")
        self._assert("hints" in validated, "source validation should expose hints")
        self._assert(any(item["code"] == "VIDEO_NOT_READY" for item in validated["hints"]), "video not ready should be a hint during validate")
        self._assert(any(item["code"] == "COVER_NOT_UPLOADED" for item in validated["hints"]), "missing cover should be a hint during validate")
        self._assert(any(item["code"] == "SUBTITLE_NOT_UPLOADED" for item in validated["hints"]), "missing subtitle should be a hint during validate")

        malformed = self._ok(
            "POST",
            f"/api/me/tutorials/{tutorial_id}/source/validate",
            token=creator["token"],
            json_body={"content": "---\n00:xx:00 - 00:00:20\n>- bad <-\n---\n## Step 1"},
        )["data"]
        self._assert(malformed["valid"] is False, "malformed timestamp should fail validation")
        self._assert(any(error["code"] == "TIMESTAMP_FORMAT_INVALID" for error in malformed["errors"]), "malformed timestamp code should be returned")

        empty_brief = self._ok(
            "POST",
            f"/api/me/tutorials/{tutorial_id}/source/validate",
            token=creator["token"],
            json_body={"content": "---\n00:00:00.000 - 00:00:01.000\n---\n## Step 1"},
        )["data"]
        self._assert(any(item["code"] == "STEP_BRIEF_EMPTY" for item in empty_brief["hints"]), "empty metadata brief should be a hint")

        video_body = b"creator e2e video bytes"
        self._upload_resource(
            creator,
            "VIDEO",
            "VIDEO",
            video_id,
            "upload_source_video",
            "source.mp4",
            video_body,
            "video/mp4",
        )
        transcode = self._ok("POST", f"/api/me/tutorials/{tutorial_id}/videos/{video_id}/transcode", token=creator["token"])["data"]
        self._assert(transcode["videoStatus"] == "READY", "media-disabled transcode fallback should mark video READY")
        self._assert(transcode["pipeline"]["status"] == "SUCCEEDED", "transcode should expose nested pipeline status")
        self._assert(transcode["playbackUrl"] and transcode["posterUrl"], "transcode fallback should fill playback and poster")
        status = self._ok("GET", f"/api/me/tutorials/{tutorial_id}/videos/{video_id}/transcode-status", token=creator["token"])["data"]
        self._assert(status["videoStatus"] == "READY" and status["pipeline"]["status"] == "SUCCEEDED", "transcode-status should expose READY pipeline")

        vtt_body = b"WEBVTT\n\n00:00.000 --> 00:01.000\nCreate the thing.\n"
        completed_vtt = self._upload_resource(
            creator,
            "SUBTITLE",
            "VIDEO",
            video_id,
            "upload_subtitle",
            "zh-CN.vtt",
            vtt_body,
            "text/vtt",
            metadata={"language": "zh-CN", "format": "vtt", "label": "Chinese"},
        )
        self._assert(completed_vtt["status"] == "COMPLETED", "VTT upload session should complete")
        rejected_srt = self._request(
            "POST",
            "/api/resources/upload-sessions",
            token=creator["token"],
            json_body={
                "resourceType": "SUBTITLE",
                "ownerType": "VIDEO",
                "ownerId": video_id,
                "purpose": "upload_subtitle",
                "fileName": "zh-CN.srt",
                "contentType": "application/x-subrip",
                "sizeBytes": 10,
                "sha256": self._sha(b"bad-subtitle"),
                "metadata": {"language": "zh-CN", "format": "srt", "label": "Chinese"},
            },
        )
        self._expect_error(rejected_srt, 400, 40002, "SRT subtitle upload should be rejected")

        preview = self._ok("GET", f"/api/me/tutorials/{tutorial_id}/preview-workspace", token=creator["token"])["data"]
        self._assert(preview["author"]["id"] == creator["id"] and "avatarUrl" in preview["author"], "preview should include author id and avatarUrl")
        self._assert("content" not in preview["source"], "preview source should not include source content")
        self._assert("?expires=" in preview["source"]["url"] and "&sign=" in preview["source"]["url"], "preview source URL should be signed")
        self._assert(preview["viewerState"]["liked"] is False, "preview viewerState should default liked false")
        self._assert(preview["tutorial"]["stats"]["viewCount"] == 0, "preview tutorial stats should default viewCount 0")
        self._assert(preview["video"]["playbackUrl"], "preview should include playback URL")
        self._assert(preview["video"]["durationMs"], "preview should include durationMs")
        track = self._find_track(preview["video"]["tracks"], "zh-CN")
        self._assert(track["url"], "uploaded VTT track should have preview URL")
        self._assert("?expires=" in track["url"] and "&sign=" in track["url"], "private VTT preview URL should be signed")

        submitted = self._ok("POST", f"/api/tutorials/{tutorial_id}/submit-review", token=creator["token"])["data"]
        self._assert(submitted["id"] == tutorial_id, "submit-review should return id")
        self._assert(submitted["reviewStatus"] == "PENDING_REVIEW", "submit-review should move to PENDING_REVIEW")
        locked = self._request("PUT", f"/api/me/tutorials/{tutorial_id}/source", token=creator["token"], json_body={"content": "## Changed"})
        self._expect_error(locked, 409, 40920, "PUT source should be locked after submit-review")
        locked_source = self._ok("GET", f"/api/me/tutorials/{tutorial_id}/source", token=creator["token"])["data"]
        self._assert(locked_source["content"] == source, "locked source should remain unchanged")

        approved = self._ok("POST", f"/api/tutorials/{tutorial_id}/review/approve", token=admin["token"])["data"]
        self._assert(approved["id"] == tutorial_id and approved["publishedAt"], "approval should return id and publishedAt")
        self._assert(approved["videoStatus"] == "READY", "approval should keep READY video")
        detail = self._ok("GET", f"/api/me/tutorials/{tutorial_id}", token=creator["token"])["data"]
        self._assert(detail["status"] == "PUBLISHED" and detail["reviewStatus"] == "APPROVED", "detail should show published approved tutorial")
        self._assert(detail["primaryVideo"]["status"] == "READY", "detail should keep primary video READY")

        home = self._ok("GET", "/api/tutorials", params={"sort": "LATEST", "page": 1, "size": 20})["data"]
        self._find_by_id(home["items"], tutorial_id)
        workspace = self._ok("GET", f"/api/tutorials/{tutorial_id}/workspace", token=creator["token"])["data"]
        self._assert(workspace["video"]["playbackUrl"] and workspace["video"]["posterUrl"], "public workspace should expose playback and poster")
        self._assert(workspace["source"]["url"].startswith("/file/private/"), "public workspace should expose private source through signed URL")
        self._assert("?expires=" in workspace["source"]["url"] and "&sign=" in workspace["source"]["url"], "public workspace private source should be signed")
        self._find_track(workspace["video"]["tracks"], "zh-CN")

    def _register_login(self, username: str) -> dict[str, Any]:
        password = "123456"
        self._ok(
            "POST",
            "/api/auth/register",
            json_body={"username": username, "nickname": username, "email": f"{username}@example.com", "password": password},
        )
        return self._login(username, password)

    def _login(self, username: str, password: str) -> dict[str, Any]:
        login = self._ok("POST", "/api/auth/login", json_body={"account": username, "password": password})["data"]
        token = login["accessToken"]
        user = login["user"]
        return {"id": int(user["id"]), "username": username, "token": token, "role": user["role"]}

    def _upload_resource(
        self,
        user: dict[str, Any],
        resource_type: str,
        owner_type: str,
        owner_id: int,
        purpose: str,
        file_name: str,
        body: bytes,
        content_type: str,
        metadata: dict[str, str] | None = None,
    ) -> dict[str, Any]:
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
        if metadata:
            request["metadata"] = metadata
        created = self._ok("POST", "/api/resources/upload-sessions", token=user["token"], json_body=request)["data"]
        put = self.session.put(
            self.base_url + created["url"],
            data=body,
            headers={"Authorization": f"Bearer {created['writeToken']}", "Content-Type": content_type},
            timeout=30,
        )
        self._assert(put.status_code in (200, 201, 204), f"PUT {created['url']} failed: {put.status_code} {put.text[:200]}")
        self._record("PUT upload object", method="PUT", path=created["url"], status=put.status_code, assertion=f"{purpose} object uploaded")
        return self._ok(
            "POST",
            f"/api/resources/upload-sessions/{created['uploadSessionId']}/complete",
            token=user["token"],
            json_body={"sizeBytes": len(body), "sha256": self._sha(body)},
        )["data"]

    def _request(
        self,
        method: str,
        path: str,
        token: str | None = None,
        json_body: Any | None = None,
        params: dict[str, Any] | None = None,
    ) -> requests.Response:
        headers = {}
        if token is not None:
            headers["Authorization"] = f"Bearer {token}"
        return self.session.request(method, self.base_url + path, headers=headers, json=json_body, params=params, timeout=30)

    def _ok(
        self,
        method: str,
        path: str,
        token: str | None = None,
        json_body: Any | None = None,
        params: dict[str, Any] | None = None,
    ) -> dict[str, Any]:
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
        entry = {
            "name": f"{method} {path}",
            "ok": ok,
            "method": method,
            "path": path,
            "status": response.status_code,
            "code": body.get("code") if isinstance(body, dict) else None,
        }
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

    def _find_track(self, tracks: list[dict[str, Any]], language: str) -> dict[str, Any]:
        for track in tracks:
            if track.get("language") == language or track.get("srclang") == language:
                return track
        raise AssertionError(f"Could not find track language {language}")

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
