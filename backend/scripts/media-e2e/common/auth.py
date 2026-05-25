from __future__ import annotations

from dataclasses import dataclass

from common.assertions import api_data
from common.http_client import HttpClient


PASSWORD = "123456"


@dataclass(frozen=True)
class E2eUser:
    id: int
    username: str
    password: str
    access_token: str


def register_and_login(client: HttpClient, username: str, nickname: str) -> E2eUser:
    client.post(
        "/api/auth/register",
        {
            "username": username,
            "nickname": nickname,
            "email": f"{username}@media-e2e.local",
            "password": PASSWORD,
        },
    )
    return login(client, username, PASSWORD)


def login(client: HttpClient, account: str, password: str) -> E2eUser:
    data = api_data(client.post("/api/auth/login", {"account": account, "password": password}))
    return E2eUser(
        id=int(data["user"]["id"]),
        username=data["user"]["username"],
        password=password,
        access_token=data["accessToken"],
    )
