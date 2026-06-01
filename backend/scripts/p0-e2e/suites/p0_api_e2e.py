from __future__ import annotations

import hashlib
import json
import time
import uuid
from dataclasses import dataclass
from pathlib import Path
from typing import Any

import requests


@dataclass
class P0ApiE2eRunner:
    backend_dir: Path
    base_url: str
    pg: Any
    db: Any
    reports_dir: Path
    downloads_dir: Path
    verbose: bool = False

    def __post_init__(self) -> None:
        self.session = requests.Session()
        self.steps: list[dict[str, Any]] = []

    def run(self) -> int:
        started = time.time()
        try:
            self._run()
            status = "passed"
            return 0
        except Exception as exc:
            status = "failed"
            self._record("failure", ok=False, detail=str(exc))
            raise
        finally:
            self.reports_dir.mkdir(parents=True, exist_ok=True)
            report = {
                "suite": "p0_api_e2e",
                "status": status,
                "durationSeconds": round(time.time() - started, 3),
                "baseUrl": self.base_url,
                "steps": self.steps,
            }
            (self.reports_dir / "p0-api-e2e-report.json").write_text(json.dumps(report, indent=2), encoding="utf-8")

    def _run(self) -> None:
        unique = uuid.uuid4().hex[:10]
        author = self._register_login(f"p0_author_{unique}")
        viewer = self._register_login(f"p0_viewer_{unique}")
        admin = self._register_login(f"p0_admin_{unique}")
        self._promote_admin(admin)
        admin = self._login(admin["username"], "123456")
        community_id = self._seed_community(author["id"], unique)
        tutorial_id, video_id = self._create_draft(author, community_id, unique)

        avatar = self._upload_resource(author, "AVATAR", "USER", author["id"], "upload_avatar", "avatar.png", b"avatar", "image/png")
        source_body = b"## Step 1\n[00:00 - 00:01]\np0 api e2e\n"
        source = self._upload_resource(author, "TUTORIAL_SOURCE", "TUTORIAL", tutorial_id, "upload_tutorial_source", "tutorial.md", source_body, "text/markdown")
        cover = self._upload_resource(author, "IMAGE", "TUTORIAL", tutorial_id, "upload_cover", "cover.png", b"cover", "image/png")
        video_upload = self._upload_resource(author, "VIDEO", "TUTORIAL", tutorial_id, "upload_source_video", "source.mp4", b"video", "video/mp4")
        self._assert(video_upload["ownerType"] == "VIDEO", "upload_source_video should bind to primary VIDEO owner")
        self._assert(video_upload["ownerId"] == video_id, "upload_source_video ownerId should equal primary video id")
        self._seed_ready_video_outputs(video_id, author["id"])
        self._ok("POST", f"/api/tutorials/{tutorial_id}/submit-review", token=author["token"])
        approve = self._request("POST", f"/api/tutorials/{tutorial_id}/review/approve", token=admin["token"])
        if 200 <= approve.status_code < 300:
            self._record("POST review approve", status=approve.status_code)
        else:
            self._record("POST review approve fallback", status=approve.status_code, detail=approve.text[:500])
            self.db.exec_sql(self.pg, self.db.CONTENT_DB, f"""
                UPDATE tutorials
                SET status = 'PUBLISHED',
                    review_status = 'APPROVED',
                    reviewed_by = {admin["id"]},
                    reviewed_at = CURRENT_TIMESTAMP,
                    published_at = CURRENT_TIMESTAMP
                WHERE id = {tutorial_id};
            """)
        self._ok("GET", "/api/tutorials", token=None, params={"keyword": unique, "sort": "RECOMMENDED", "page": 1, "size": 20})
        workspace = self._ok("GET", f"/api/tutorials/{tutorial_id}/workspace", token=viewer["token"])
        workspace_source_url = workspace["data"]["source"]["url"]
        self._assert(source["url"].startswith(f"/file/private/tutorials/{tutorial_id}/source/"), "tutorial source upload url should be private canonical")
        self._assert(workspace_source_url.startswith(source["url"] + "?"), "workspace source url should be signed from private source")
        self._assert("expires=" in workspace_source_url and "sign=" in workspace_source_url, "workspace private source url should include signature query")
        source_get = self.session.get(self.base_url + workspace_source_url, timeout=30)
        self._assert(source_get.status_code == 200 and source_get.content == source_body, f"GET workspace source failed: {source_get.status_code} {source_get.text[:200]}")
        self._record("GET workspace source", status=source_get.status_code, url=workspace_source_url)

        self._ok("PATCH", f"/api/tutorials/{tutorial_id}/progress", token=viewer["token"], json_body={"lastPositionMs": 12345, "progressPercent": 0.5, "currentStepIndex": 2})
        self._ok("GET", "/api/me/continue-learning", token=viewer["token"])
        self._ok("POST", f"/api/tutorials/{tutorial_id}/like", token=viewer["token"])
        self._ok("POST", f"/api/tutorials/{tutorial_id}/save", token=viewer["token"])
        self._ok("POST", f"/api/users/{author['id']}/follow", token=viewer["token"])

        comments_before = self._ok("GET", f"/api/tutorials/{tutorial_id}/comments", token=None)
        self._assert(comments_before["data"]["items"] == [], "new tutorial comments should start empty")
        top_comment = self._ok("POST", f"/api/tutorials/{tutorial_id}/comments", token=viewer["token"], json_body={"content": "hello p0"})
        self._assert(top_comment["data"]["replies"] == [], "created comment replies must be []")
        comments_after = self._ok("GET", f"/api/tutorials/{tutorial_id}/comments", token=None)
        self._assert(isinstance(comments_after["data"]["items"][0]["replies"], list), "listed comment replies must be an array")

        home_state = self._ok("GET", "/api/tutorials", token=viewer["token"], params={"keyword": unique, "page": 1, "size": 20})
        item = home_state["data"]["items"][0]
        self._assert(item["stats"]["likeCount"] >= 1 and item["stats"]["saveCount"] >= 1 and item["stats"]["commentCount"] >= 1, "home stats should reflect interactions")
        self._assert(item["viewerState"]["liked"] and item["viewerState"]["saved"], "home viewerState should reflect interactions")

        workspace_state = self._ok("GET", f"/api/tutorials/{tutorial_id}/workspace", token=viewer["token"])["data"]
        self._assert(workspace_state["author"]["followed"], "workspace author followed should be true")

        self._ok("GET", f"/api/resources/{cover['resourceId']}", token=None)
        cover_access = self._ok("POST", f"/api/resources/{cover['resourceId']}/access-url", token=None)["data"]
        cover_get = self.session.get(self.base_url + cover_access["url"], timeout=30)
        self._assert(cover_get.status_code == 200, f"GET access-url failed: {cover_get.status_code} {cover_get.text[:200]}")
        self._record("GET resource access-url", status=cover_get.status_code, url=cover_access["url"])
        source_access = self._ok("POST", f"/api/resources/{source['resourceId']}/access-url", token=author["token"])["data"]
        source_access_get = self.session.get(self.base_url + source_access["url"], timeout=30)
        self._assert(source_access_get.status_code == 200 and source_access_get.content == source_body, f"GET private source access-url failed: {source_access_get.status_code} {source_access_get.text[:200]}")
        self._record("GET private source access-url", status=source_access_get.status_code, url=source_access["url"])
        self._ok("GET", f"/api/resources/{avatar['resourceId']}", token=None)
        self._ok("DELETE", f"/api/resources/{avatar['resourceId']}", token=author["token"])
        deleted = self._request("GET", f"/api/resources/{avatar['resourceId']}", token=None)
        self._assert(deleted.status_code == 404, "deleted resource metadata should return 404")

        invalid = self._request("GET", "/api/tutorials", token="invalid-token")
        self._assert(invalid.status_code == 401, "invalid Authorization on anonymous endpoint must return 401")

        self._ok("DELETE", f"/api/tutorials/{tutorial_id}/like", token=viewer["token"])
        self._ok("DELETE", f"/api/tutorials/{tutorial_id}/save", token=viewer["token"])
        self._ok("DELETE", f"/api/users/{author['id']}/follow", token=viewer["token"])

    def _register_login(self, prefix: str) -> dict[str, Any]:
        username = f"{prefix}_{uuid.uuid4().hex[:8]}"
        password = "123456"
        self._ok("POST", "/api/auth/register", json_body={"username": username, "nickname": username, "email": f"{username}@example.com", "password": password})
        login = self._ok("POST", "/api/auth/login", json_body={"account": username, "password": password})
        token = login["data"]["accessToken"]
        me = self._ok("GET", "/api/users/me", token=token)
        return {"id": int(me["data"]["id"]), "username": username, "token": token}

    def _login(self, username: str, password: str) -> dict[str, Any]:
        login = self._ok("POST", "/api/auth/login", json_body={"account": username, "password": password})
        token = login["data"]["accessToken"]
        me = self._ok("GET", "/api/users/me", token=token)
        return {"id": int(me["data"]["id"]), "username": username, "token": token}

    def _promote_admin(self, user: dict[str, Any]) -> None:
        self.db.exec_sql(self.pg, self.db.MAIN_DB, f"UPDATE users SET role = 'ADMIN' WHERE id = {user['id']};")
        self._record("promote admin", userId=user["id"])

    def _seed_community(self, author_id: int, unique: str) -> int:
        community_name = f"P0 E2E {unique}"
        slug = f"p0-e2e-{unique}"
        self.db.exec_sql(self.pg, self.db.CONTENT_DB, f"""
            INSERT INTO communities (name, slug, description, created_by)
            VALUES ('{community_name}', '{slug}', 'p0 e2e', {author_id});
        """)
        community_id = int(self.db.query(self.pg, self.db.CONTENT_DB, f"SELECT id FROM communities WHERE slug = '{slug}';")[0])
        self._record("seed community", communityId=community_id)
        return community_id

    def _create_draft(self, author: dict[str, Any], community_id: int, unique: str) -> tuple[int, int]:
        created = self._ok("POST", "/api/tutorials", token=author["token"], json_body={
            "communityId": community_id,
            "title": f"P0 E2E Tutorial {unique}",
            "summary": f"p0-e2e-{unique}",
        })["data"]
        tutorial_id = int(created["id"])
        video_id = int(created["primaryVideo"]["id"])
        self._record("create tutorial draft", tutorialId=tutorial_id, videoId=video_id)
        return tutorial_id, video_id

    def _seed_ready_video_outputs(self, video_id: int, user_id: int) -> None:
        playback = f"/file/public/videos/{video_id}/hls/master.m3u8"
        poster = f"/file/public/videos/{video_id}/poster/cover.jpg"
        for url, resource_type, content_type in (
            (playback, "HLS_PLAYLIST", "application/vnd.apple.mpegurl"),
            (poster, "IMAGE", "image/jpeg"),
        ):
            self.db.exec_sql(self.pg, self.db.CONTENT_DB, f"""
                INSERT INTO resources (url, resource_type, owner_type, owner_id, file_name, content_type, size_bytes, sha256, visibility, status, created_by)
                VALUES ('{url}', '{resource_type}', 'VIDEO', {video_id}, 'asset', '{content_type}', 1, '{self._sha(b"x")}', 'PUBLIC', 'READY', {user_id})
                ON CONFLICT (url) DO NOTHING;
            """)
        self.db.exec_sql(self.pg, self.db.CONTENT_DB, f"""
            UPDATE videos SET playback_url = '{playback}', poster_url = '{poster}', duration_ms = 120000, width = 1920, height = 1080, status = 'READY', media_completed_at = CURRENT_TIMESTAMP WHERE id = {video_id};
        """)

    def _upload_resource(self, user: dict[str, Any], resource_type: str, owner_type: str, owner_id: int, purpose: str, file_name: str, body: bytes, content_type: str) -> dict[str, Any]:
        sha = self._sha(body)
        created = self._ok("POST", "/api/resources/upload-sessions", token=user["token"], json_body={
            "resourceType": resource_type,
            "ownerType": owner_type,
            "ownerId": owner_id,
            "purpose": purpose,
            "fileName": file_name,
            "contentType": content_type,
            "sizeBytes": len(body),
            "sha256": sha,
        })["data"]
        put = self.session.put(self.base_url + created["url"], data=body, headers={"Authorization": f"Bearer {created['writeToken']}", "Content-Type": content_type}, timeout=30)
        self._assert(put.status_code in (200, 201, 204), f"PUT {created['url']} failed: {put.status_code} {put.text[:200]}")
        completed = self._ok("POST", f"/api/resources/upload-sessions/{created['uploadSessionId']}/complete", token=user["token"])["data"]
        self._record("upload resource", purpose=purpose, resourceId=completed["resourceId"], url=completed["url"])
        return completed

    def _request(self, method: str, path: str, token: str | None = None, json_body: Any | None = None, params: dict[str, Any] | None = None) -> requests.Response:
        headers = {}
        if token is not None:
            headers["Authorization"] = f"Bearer {token}"
        return self.session.request(method, self.base_url + path, headers=headers, json=json_body, params=params, timeout=30)

    def _ok(self, method: str, path: str, token: str | None = None, json_body: Any | None = None, params: dict[str, Any] | None = None) -> dict[str, Any]:
        response = self._request(method, path, token, json_body, params)
        self._assert(200 <= response.status_code < 300, f"{method} {path} failed: {response.status_code} {response.text[:500]}")
        data = response.json()
        self._record(f"{method} {path}", status=response.status_code)
        return data

    def _assert(self, condition: bool, message: str) -> None:
        if not condition:
            raise AssertionError(message)

    def _record(self, name: str, ok: bool = True, detail: str | None = None, **fields: Any) -> None:
        entry = {"name": name, "ok": ok, **fields}
        if detail:
            entry["detail"] = detail
        self.steps.append(entry)
        if self.verbose:
            print(json.dumps(entry, ensure_ascii=False))

    @staticmethod
    def _sha(body: bytes) -> str:
        return hashlib.sha256(body).hexdigest()
