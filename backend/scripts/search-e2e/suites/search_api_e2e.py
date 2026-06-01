from __future__ import annotations

import json
import hashlib
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any


@dataclass
class StepResult:
    name: str
    ok: bool
    detail: str = ""


@dataclass
class HttpResponse:
    status: int
    body: dict[str, Any] | None


class SearchApiE2eRunner:
    def __init__(self, backend_dir: Path, base_url: str, reports_dir: Path, verbose: bool = False) -> None:
        self.backend_dir = backend_dir
        self.base_url = base_url
        self.reports_dir = reports_dir
        self.verbose = verbose
        self.steps: list[StepResult] = []

    def run(self) -> int:
        try:
            self._run_flow()
        except Exception as exc:  # noqa: BLE001 - black-box report should capture unexpected failures.
            self.steps.append(StepResult("unexpected failure", False, str(exc)))
        self._write_report()
        return 0 if all(step.ok for step in self.steps) else 1

    def _run_flow(self) -> None:
        unique = str(int(time.time() * 1000))
        admin_token = self._login("search-e2e-admin", "e2e12345")
        creator = self._register(f"search_creator_{unique}", "Search Creator Needle", f"search_creator_{unique}@example.com", "e2e12345")
        viewer = self._register(f"search_viewer_{unique}", "Search Viewer", f"search_viewer_{unique}@example.com", "e2e12345")
        community = self._create_community(admin_token, f"Search Needle {unique}", f"search-needle-{unique}")
        tutorial_id = self._create_tutorial_with_creator_flow(
            creator["accessToken"],
            admin_token,
            community["id"],
            f"Search Needle Tutorial {unique}",
            "Search API E2E tutorial summary",
        )

        self._assert_search("anonymous tutorial search", None, {"q": "Needle", "type": "TUTORIAL"}, "TUTORIAL", tutorial_id)
        self._assert_search("authenticated all search", viewer["accessToken"], {"q": "Needle", "type": "ALL"}, "TUTORIAL", tutorial_id)
        self._assert_search("user search", viewer["accessToken"], {"q": f"search_creator_{unique}", "type": "USER"}, "USER", creator["user"]["id"])
        self._assert_search("community search", viewer["accessToken"], {"q": f"search-needle-{unique}", "type": "COMMUNITY"}, "COMMUNITY", community["id"])

        invalid = self._request("GET", "/api/search?q=Needle", token="invalid-token", expected=None)
        self._record("invalid token returns 401", invalid.status == 401, f"status={invalid.status}")

    def _create_tutorial_with_creator_flow(
        self,
        creator_token: str,
        admin_token: str,
        community_id: int,
        title: str,
        summary: str,
    ) -> int:
        created = self._request_json(
            "POST",
            "/api/tutorials",
            {"communityId": community_id, "title": title, "summary": summary},
            creator_token,
        )["data"]
        tutorial_id = int(created["id"])
        video_id = int(created["primaryVideo"]["id"])
        source = (
            "## Step 1\n"
            "[00:00 - 00:01]\n"
            "Search Needle setup.\n\n"
            "## Step 2\n"
            "[00:01 - 00:02]\n"
            "Search API assertion."
        )
        self._request_json("PUT", f"/api/me/tutorials/{tutorial_id}/source", {"content": source}, creator_token)
        video_body = b"search e2e video bytes"
        upload = self._request_json(
            "POST",
            "/api/resources/upload-sessions",
            {
                "resourceType": "VIDEO",
                "ownerType": "VIDEO",
                "ownerId": video_id,
                "purpose": "upload_source_video",
                "fileName": "search-e2e.mp4",
                "contentType": "video/mp4",
                "sizeBytes": len(video_body),
                "sha256": hashlib.sha256(video_body).hexdigest(),
            },
            creator_token,
        )["data"]
        self._put_object(upload["url"], upload["writeToken"], video_body, "video/mp4")
        self._request_json("POST", f"/api/resources/upload-sessions/{upload['uploadSessionId']}/complete", None, creator_token)
        self._request_json("POST", f"/api/me/tutorials/{tutorial_id}/videos/{video_id}/transcode", None, creator_token)
        self._wait_video_ready(creator_token, tutorial_id, video_id)
        self._request_json("POST", f"/api/tutorials/{tutorial_id}/submit-review", {}, creator_token)
        self._request_json("POST", f"/api/tutorials/{tutorial_id}/review/approve", {}, admin_token)
        return tutorial_id

    def _wait_video_ready(self, token: str, tutorial_id: int, video_id: int) -> None:
        for _ in range(30):
            data = self._request_json("GET", f"/api/me/tutorials/{tutorial_id}/videos/{video_id}/transcode-status", None, token)["data"]
            if data.get("videoStatus") == "READY" or data.get("status") == "READY":
                return
            time.sleep(1)
        raise RuntimeError("video did not reach READY")

    def _register(self, username: str, nickname: str, email: str, password: str) -> dict[str, Any]:
        self._request_json("POST", "/api/auth/register", {
            "username": username,
            "nickname": nickname,
            "email": email,
            "password": password,
        })
        login = self._request_json("POST", "/api/auth/login", {"account": username, "password": password})["data"]
        return {"accessToken": login["accessToken"], "user": login["user"]}

    def _login(self, account: str, password: str) -> str:
        data = self._request_json("POST", "/api/auth/login", {"account": account, "password": password})["data"]
        return data["accessToken"]

    def _create_community(self, token: str, name: str, slug: str) -> dict[str, Any]:
        return self._request_json("POST", "/api/communities", {"name": name, "slug": slug, "description": f"{name} desc"}, token)["data"]

    def _assert_search(self, name: str, token: str | None, params: dict[str, str], expected_type: str, expected_id: int) -> None:
        query = urllib.parse.urlencode(params)
        response = self._request_json("GET", f"/api/search?{query}", None, token)
        data = response["data"]
        items = data["items"]
        ok = "counts" not in data and any(item["type"] == expected_type and (item[expected_type.lower()]["id"] == expected_id) for item in items)
        for item in items:
            if item["type"] != expected_type or item[expected_type.lower()]["id"] != expected_id:
                continue
            ok = ok and self._matches_contract(item, token is not None)
            break
        self._record(name, ok, f"expected {expected_type} id={expected_id}, got {items}")

    def _matches_contract(self, item: dict[str, Any], authenticated: bool) -> bool:
        matched_fields = item.get("matchedFields", [])
        if any(field != field.upper() for field in matched_fields):
            return False
        if item["type"] == "TUTORIAL":
            tutorial = item["tutorial"]
            return (
                set(tutorial["stats"].keys()) == {"likeCount", "commentCount", "saveCount"}
                and ("viewerState" in tutorial)
                and ((tutorial["viewerState"] is not None) == authenticated)
            )
        if item["type"] == "USER":
            user = item["user"]
            return (
                set(user["stats"].keys()) == {"publishedTutorialCount", "followerCount"}
                and "followerCount" not in user
                and "followed" not in user
                and "self" not in user
                and ((user.get("viewerState") is not None) == authenticated)
            )
        if item["type"] == "COMMUNITY":
            community = item["community"]
            return set(community["stats"].keys()) == {"tutorialCount", "followerCount"} and "status" not in community
        return False

    def _put_object(self, path: str, write_token: str, body: bytes, content_type: str) -> None:
        request = urllib.request.Request(f"{self.base_url}{path}", data=body, method="PUT")
        request.add_header("Authorization", f"Bearer {write_token}")
        request.add_header("Content-Type", content_type)
        with urllib.request.urlopen(request, timeout=30) as response:
            ok = response.status in (200, 201, 204)
            self._record("PUT upload object", ok, f"status={response.status}")
            if not ok:
                raise RuntimeError(f"PUT {path} failed with status {response.status}")

    def _request_json(self, method: str, path: str, payload: dict[str, Any] | None = None, token: str | None = None) -> dict[str, Any]:
        response = self._request(method, path, payload, token, expected=200)
        if response.body is None:
            raise RuntimeError(f"{method} {path} returned empty body")
        return response.body

    def _request(self, method: str, path: str, payload: dict[str, Any] | None = None, token: str | None = None, expected: int | None = 200) -> HttpResponse:
        data = None if payload is None else json.dumps(payload).encode("utf-8")
        request = urllib.request.Request(f"{self.base_url}{path}", data=data, method=method)
        request.add_header("Accept", "application/json")
        if payload is not None:
            request.add_header("Content-Type", "application/json")
        if token:
            request.add_header("Authorization", f"Bearer {token}")
        try:
            with urllib.request.urlopen(request, timeout=20) as response:
                body = self._decode(response.read())
                result = HttpResponse(response.status, body)
        except urllib.error.HTTPError as exc:
            result = HttpResponse(exc.code, self._decode(exc.read()))
        if expected is not None and result.status != expected:
            raise RuntimeError(f"{method} {path} expected {expected}, got {result.status}: {result.body}")
        if self.verbose:
            print(method, path, result.status)
        return result

    def _decode(self, raw: bytes) -> dict[str, Any] | None:
        if not raw:
            return None
        return json.loads(raw.decode("utf-8"))

    def _record(self, name: str, ok: bool, detail: str = "") -> None:
        self.steps.append(StepResult(name, ok, detail if not ok or self.verbose else ""))

    def _write_report(self) -> None:
        self.reports_dir.mkdir(parents=True, exist_ok=True)
        report = {
            "suite": "search-api-e2e",
            "passed": all(step.ok for step in self.steps),
            "steps": [step.__dict__ for step in self.steps],
        }
        (self.reports_dir / "search-api-e2e-report.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
