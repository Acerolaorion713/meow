from __future__ import annotations

import base64
import json
import time
import uuid
from dataclasses import dataclass
from pathlib import Path

import jwt
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import rsa


@dataclass(frozen=True)
class KeyMaterial:
    private_key_path: Path
    jwks_path: Path
    kid: str
    issuer: str


def _b64url_uint(value: int) -> str:
    raw = value.to_bytes((value.bit_length() + 7) // 8, "big")
    return base64.urlsafe_b64encode(raw).decode("ascii").rstrip("=")


def _jwks_for(private_key: rsa.RSAPrivateKey, kid: str) -> dict:
    pub = private_key.public_key().public_numbers()
    return {
        "keys": [
            {
                "kty": "RSA",
                "kid": kid,
                "use": "sig",
                "alg": "RS256",
                "n": _b64url_uint(pub.n),
                "e": _b64url_uint(pub.e),
            }
        ]
    }


def _write_private_key(private_key: rsa.RSAPrivateKey, out: Path, passphrase: str | None) -> None:
    enc = (
        serialization.BestAvailableEncryption(passphrase.encode("utf-8"))
        if passphrase
        else serialization.NoEncryption()
    )
    pem = private_key.private_bytes(
        encoding=serialization.Encoding.PEM,
        format=serialization.PrivateFormat.PKCS8,
        encryption_algorithm=enc,
    )
    out.write_bytes(pem)


def create_keypair(root: Path, name: str, kid: str, issuer: str, passphrase: str | None) -> KeyMaterial:
    private_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    private_key_path = root / f"{name}-private.pem"
    jwks_path = root / f"{name}-jwks.json"
    _write_private_key(private_key, private_key_path, passphrase)
    jwks_path.write_text(json.dumps(_jwks_for(private_key, kid), indent=2) + "\n", encoding="utf-8")
    return KeyMaterial(private_key_path=private_key_path, jwks_path=jwks_path, kid=kid, issuer=issuer)


def load_private_key(path: Path, passphrase: str | None) -> rsa.RSAPrivateKey:
    key = serialization.load_pem_private_key(
        path.read_bytes(), password=passphrase.encode("utf-8") if passphrase else None
    )
    if not isinstance(key, rsa.RSAPrivateKey):
        raise ValueError(f"{path} is not RSA private key")
    return key


def make_user_jwt(secret: str, issuer: str, user_id: int = 1, ttl_seconds: int = 3600) -> str:
    now = int(time.time())
    payload = {
        "iss": issuer,
        "sub": str(user_id),
        "userId": user_id,
        "username": "media_oss_e2e",
        "role": "USER",
        "type": "ACCESS",
        "iat": now,
        "exp": now + ttl_seconds,
    }
    return jwt.encode(payload, secret, algorithm="HS256")


def make_write_token(
    *, private_key_path: Path, passphrase: str | None, issuer: str, kid: str, bucket: str, key: str, action: str
) -> str:
    private_key = load_private_key(private_key_path, passphrase)
    now = int(time.time())
    payload = {
        "iss": issuer,
        "sub": "user:e2e",
        "jti": str(uuid.uuid4()),
        "aud": "meow-oss",
        "action": action,
        "bucket": bucket,
        "key": key,
        "iat": now,
        "exp": now + 300,
    }
    return jwt.encode(payload, private_key, algorithm="RS256", headers={"kid": kid})
