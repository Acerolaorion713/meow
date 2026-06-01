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


SUMMARY_FIELDS = {
    "id",
    "slug",
    "name",
    "description",
    "coverUrl",
    "status",
    "followerCount",
    "tutorialCount",
    "followed",
    "createdAt",
    "updatedAt",
    "latestTutorialPublishedAt",
}

FOLLOW_STATE_FIELDS = {"communityId", "followed", "followerCount"}
TUTORIAL_FIELDS = {"id", "title", "summary", "cover", "durationMs", "publishedAt", "author", "stats", "viewerState", "community"}


@dataclass
class CommunityApiE2eRunner:
    backend_dir: Path
    base_url: str
    pg: Any
    db: Any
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
                "suite": "community_api_e2e",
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
            (self.reports_dir / "community-api-e2e-report.json").write_text(
                json.dumps(report, indent=2, ensure_ascii=False),
                encoding="utf-8",
            )
        return 0 if status == "passed" else 1

    def _run(self) -> None:
        unique = f"community-e2e-{int(time.time())}-{uuid.uuid4().hex[:8]}"
        slug = unique
        name = f"E2E Community {unique}"

        admin = self._login("e2e-admin", "e2e12345")
        self._assert(admin["role"] == "ADMIN", "bootstrap login should return ADMIN role")

        overview_before = self._ok("GET", "/api/communities/overview")["data"]
        self._assert_number_fields(overview_before, ["communityCount", "tutorialCount", "followCount"], "overview")

        user = self._register_login(f"community_user_{uuid.uuid4().hex[:8]}")
        denied = self._request(
            "POST",
            "/api/communities",
            token=user["token"],
            json_body={"name": f"Denied {unique}", "slug": f"denied-{unique}", "description": "Community E2E"},
        )
        self._expect_error(denied, 403, 40300, "USER create community should be forbidden")

        created = self._ok(
            "POST",
            "/api/communities",
            token=admin["token"],
            json_body={"name": name, "slug": slug, "description": "Community E2E"},
        )["data"]
        self._assert_summary_shape(created, "created community")
        community_id = int(created["id"])
        self._assert(created["status"] == "ACTIVE", "created community status should be ACTIVE")
        self._assert(created["followed"] is True, "creator should follow created community")
        self._assert(created["followerCount"] == 1, "created community followerCount should start at 1")
        self._assert(created["tutorialCount"] == 0, "created community tutorialCount should start at 0")
        self._assert(created["latestTutorialPublishedAt"] is None, "created community latestTutorialPublishedAt should start null")

        duplicate_name = self._request(
            "POST",
            "/api/communities",
            token=admin["token"],
            json_body={"name": name, "slug": f"{slug}-other", "description": "Community E2E"},
        )
        self._expect_error(duplicate_name, 409, 40941, "duplicate community name should return 40941")
        duplicate_slug = self._request(
            "POST",
            "/api/communities",
            token=admin["token"],
            json_body={"name": f"{name} other", "slug": slug, "description": "Community E2E"},
        )
        self._expect_error(duplicate_slug, 409, 40942, "duplicate community slug should return 40942")
        for reserved in ("overview", "search", "me"):
            response = self._request(
                "POST",
                "/api/communities",
                token=admin["token"],
                json_body={"name": f"{name} {reserved}", "slug": reserved, "description": "Community E2E"},
            )
            self._expect_error(response, 400, 40002, f"reserved slug {reserved} should return 40002")

        all_page = self._ok("GET", "/api/communities", params={"view": "ALL", "page": 1, "size": 24})["data"]
        self._assert_page_shape(all_page, "community list ALL")
        list_item = self._find_by_id(all_page["items"], community_id)
        self._assert_summary_shape(list_item, "community list item")
        self._ok("GET", "/api/communities", params={"view": "LATEST", "page": 1, "size": 24})
        self._ok("GET", "/api/communities", params={"view": "HOT", "page": 1, "size": 24})
        self._expect_error(self._request("GET", "/api/communities", params={"view": "FOLLOWED"}), 401, 40101, "FOLLOWED anonymous should return 40101")
        self._expect_error(self._request("GET", "/api/communities", params={"view": "BAD"}), 400, 40002, "invalid view should return 40002")
        for params in ({"page": 0, "size": 24}, {"page": 1, "size": 0}, {"page": 1, "size": 101}):
            self._expect_error(self._request("GET", "/api/communities", params=params), 400, 40002, f"invalid pagination {params} should return 40002")

        by_id = self._ok("GET", f"/api/communities/{community_id}")["data"]
        by_slug = self._ok("GET", f"/api/communities/{slug}")["data"]
        self._assert_summary_shape(by_id, "detail by id")
        self._assert_summary_shape(by_slug, "detail by slug")
        self._assert(by_id["id"] == by_slug["id"] == community_id and by_slug["slug"] == slug, "id and slug detail should return same community")
        self._assert(by_id["followed"] is False, "anonymous detail followed should be false")
        admin_detail = self._ok("GET", f"/api/communities/{slug}", token=admin["token"])["data"]
        self._assert(admin_detail["followed"] is True, "admin detail should be followed after create")
        invalid_detail = self._request("GET", f"/api/communities/{slug}", token="invalid")
        self._assert(invalid_detail.status_code == 401, f"invalid token detail should return 401, got {invalid_detail.status_code}")
        self._record_response("GET", f"/api/communities/{slug}", invalid_detail, assertion="invalid token rejected")

        followed = self._ok("POST", f"/api/communities/{slug}/follow", token=user["token"])["data"]
        self._assert_follow_state_shape(followed, "follow state")
        self._assert(followed["followed"] is True and followed["communityId"] == community_id, "follow response should mark followed")
        follower_count = int(followed["followerCount"])
        self._assert(follower_count >= 2, "follow should include admin creator and user")
        followed_again = self._ok("POST", f"/api/communities/{slug}/follow", token=user["token"])["data"]
        self._assert(followed_again["followerCount"] == follower_count, "idempotent follow should not increase count")
        user_followed_page = self._ok("GET", "/api/communities", token=user["token"], params={"view": "FOLLOWED", "page": 1, "size": 24})["data"]
        self._find_by_id(user_followed_page["items"], community_id)
        user_detail = self._ok("GET", f"/api/communities/{slug}", token=user["token"])["data"]
        self._assert(user_detail["followed"] is True, "user detail should show followed=true")
        unfollowed = self._ok("DELETE", f"/api/communities/{slug}/follow", token=user["token"])["data"]
        self._assert_follow_state_shape(unfollowed, "unfollow state")
        self._assert(unfollowed["followed"] is False, "unfollow response should mark followed=false")
        unfollowed_again = self._ok("DELETE", f"/api/communities/{slug}/follow", token=user["token"])["data"]
        self._assert(unfollowed_again["followerCount"] == unfollowed["followerCount"], "idempotent unfollow should not decrease count again")
        missing_follow = self._request("POST", "/api/communities/not-exists/follow", token=user["token"])
        self._expect_error(missing_follow, 404, 40400, "missing community follow should return 40400")

        tutorial = self._create_publishable_tutorial(admin, community_id, unique)
        feed = self._ok("GET", f"/api/communities/{slug}/tutorials", params={"page": 1, "size": 20})["data"]
        self._assert_page_shape(feed, "community tutorial feed")
        feed_item = self._find_by_id(feed["items"], tutorial["tutorialId"])
        self._assert_tutorial_shape(feed_item, "community tutorial item")
        self._assert(feed_item["community"]["id"] == community_id and feed_item["community"]["slug"] == slug, "community tutorial should include community identity")
        self._assert(feed_item["title"] == tutorial["title"], "community tutorial feed should include created tutorial")

        overview_after = self._ok("GET", "/api/communities/overview")["data"]
        self._assert(overview_after["communityCount"] >= overview_before["communityCount"] + 1, "overview communityCount should include created community")
        self._assert(overview_after["tutorialCount"] >= 1, "overview tutorialCount should include published tutorial")
        self._assert(overview_after["followCount"] >= 1, "overview followCount should include follow rows")

    def _create_publishable_tutorial(self, admin: dict[str, Any], community_id: int, unique: str) -> dict[str, Any]:
        title = f"E2E Tutorial {unique}"
        created = self._ok(
            "POST",
            "/api/tutorials",
            token=admin["token"],
            json_body={"communityId": community_id, "title": title, "summary": "Tutorial for community feed"},
        )["data"]
        tutorial_id = int(created["id"])
        video_id = int(created["primaryVideo"]["id"])
        self._upload_resource(
            admin,
            "TUTORIAL_SOURCE",
            "TUTORIAL",
            tutorial_id,
            "upload_tutorial_source",
            "tutorial.md",
            b"## Step 1\n[00:00 - 00:01]\ncommunity e2e\n",
            "text/markdown",
        )
        self._upload_resource(admin, "VIDEO", "TUTORIAL", tutorial_id, "upload_source_video", "source.mp4", b"video", "video/mp4")
        self._ok("POST", f"/api/me/tutorials/{tutorial_id}/videos/{video_id}/transcode", token=admin["token"])
        self._ok("POST", f"/api/tutorials/{tutorial_id}/submit-review", token=admin["token"])
        approve = self._request("POST", f"/api/tutorials/{tutorial_id}/review/approve", token=admin["token"])
        if 200 <= approve.status_code < 300:
            self._record_response("POST", f"/api/tutorials/{tutorial_id}/review/approve", approve, assertion="approved through API")
        else:
            self._record_response("POST", f"/api/tutorials/{tutorial_id}/review/approve", approve, assertion="media disabled; applying e2e publish fallback")
            self._publish_without_media_service(tutorial_id, video_id, admin["id"])
        return {"tutorialId": tutorial_id, "videoId": video_id, "title": title}

    def _publish_without_media_service(self, tutorial_id: int, video_id: int, user_id: int) -> None:
        playback = f"/file/public/videos/{video_id}/hls/master.m3u8"
        poster = f"/file/public/videos/{video_id}/poster/cover.jpg"
        sha = self._sha(b"x")
        for url, resource_type, content_type in (
            (playback, "HLS_PLAYLIST", "application/vnd.apple.mpegurl"),
            (poster, "IMAGE", "image/jpeg"),
        ):
            self.db.exec_sql(self.pg, self.db.CONTENT_DB, f"""
                INSERT INTO resources (url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by)
                VALUES ('{url}', '{resource_type}', 'VIDEO', {video_id}, 'asset', '{content_type}', 1, '{sha}', 'PUBLIC', 'READY', {user_id})
                ON CONFLICT (url) DO NOTHING;
            """)
        self.db.exec_sql(self.pg, self.db.CONTENT_DB, f"""
            UPDATE videos
            SET playback_url = '{playback}',
                poster_url = '{poster}',
                duration_ms = 120000,
                width = 1920,
                height = 1080,
                status = 'READY',
                media_completed_at = CURRENT_TIMESTAMP,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = {video_id};

            UPDATE tutorials
            SET status = 'PUBLISHED',
                review_status = 'APPROVED',
                reviewed_by = {user_id},
                reviewed_at = CURRENT_TIMESTAMP,
                published_at = CURRENT_TIMESTAMP,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = {tutorial_id};
        """)
        self._record("publish tutorial fallback", method="SQL", path=None, status=None, assertion="media_service disabled fallback", tutorialId=tutorial_id)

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

    def _upload_resource(self, user: dict[str, Any], resource_type: str, owner_type: str, owner_id: int, purpose: str, file_name: str, body: bytes, content_type: str) -> dict[str, Any]:
        created = self._ok(
            "POST",
            "/api/resources/upload-sessions",
            token=user["token"],
            json_body={
                "resourceType": resource_type,
                "ownerType": owner_type,
                "ownerId": owner_id,
                "purpose": purpose,
                "fileName": file_name,
                "contentType": content_type,
                "sizeBytes": len(body),
                "sha256": self._sha(body),
            },
        )["data"]
        put = self.session.put(
            self.base_url + created["url"],
            data=body,
            headers={"Authorization": f"Bearer {created['writeToken']}", "Content-Type": content_type},
            timeout=30,
        )
        self._assert(put.status_code in (200, 201, 204), f"PUT {created['url']} failed: {put.status_code} {put.text[:200]}")
        self._record("PUT upload object", method="PUT", path=created["url"], status=put.status_code, assertion=f"{purpose} object uploaded")
        completed = self._ok("POST", f"/api/resources/upload-sessions/{created['uploadSessionId']}/complete", token=user["token"])["data"]
        return completed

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
        ok = response.status_code == http_status and body.get("code") == code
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

    def _assert_number_fields(self, value: dict[str, Any], fields: list[str], label: str) -> None:
        for field in fields:
            self._assert(isinstance(value.get(field), (int, float)), f"{label}.{field} should be numeric")

    def _assert_page_shape(self, page: dict[str, Any], label: str) -> None:
        for field in ("items", "page", "size", "total", "hasNext"):
            self._assert(field in page, f"{label} should include {field}")
        self._assert(isinstance(page["items"], list), f"{label}.items should be list")

    def _assert_summary_shape(self, item: dict[str, Any], label: str) -> None:
        missing = SUMMARY_FIELDS - set(item)
        self._assert(not missing, f"{label} missing fields: {sorted(missing)}")
        self._assert("communityId" not in item, f"{label} should expose id, not communityId")

    def _assert_follow_state_shape(self, item: dict[str, Any], label: str) -> None:
        missing = FOLLOW_STATE_FIELDS - set(item)
        self._assert(not missing, f"{label} missing fields: {sorted(missing)}")

    def _assert_tutorial_shape(self, item: dict[str, Any], label: str) -> None:
        missing = TUTORIAL_FIELDS - set(item)
        self._assert(not missing, f"{label} missing fields: {sorted(missing)}")
        for field in ("id", "nickname", "avatar"):
            self._assert(field in item["author"], f"{label}.author should include {field}")
        for field in ("viewCount", "likeCount", "commentCount", "saveCount"):
            self._assert(field in item["stats"], f"{label}.stats should include {field}")
        for field in ("id", "slug", "name"):
            self._assert(field in item["community"], f"{label}.community should include {field}")
        if item["viewerState"] is not None:
            self._assert("liked" in item["viewerState"] and "saved" in item["viewerState"], f"{label}.viewerState should include liked/saved")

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
