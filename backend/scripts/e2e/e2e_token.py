from __future__ import annotations

import base64
import hashlib
import hmac
import json
import time
import uuid
from pathlib import Path
from typing import Any

import jwt
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import rsa


DEFAULT_JWT_ISSUER = "meow-server-e2e"
DEFAULT_JWT_SECRET = "TestSecretKeyForJwtNeedsAtLeast32Chars123456"
DEFAULT_STORAGE_TOKEN_SECRET = "TestStorageTokenSecretNeedsAtLeast32Chars123"
DEFAULT_CREDENTIAL_ISSUER = "meow-oss-e2e"
DEFAULT_CREDENTIAL_KID = "e2e-credential-key-1"
DEFAULT_CREDENTIAL_PASSPHRASE = "MeowE2eCredentialPassphrase123!"
DEFAULT_OSS_ISSUER = DEFAULT_CREDENTIAL_ISSUER
DEFAULT_OSS_KID = DEFAULT_CREDENTIAL_KID


def _b64url_uint(value: int) -> str:
    data = value.to_bytes((value.bit_length() + 7) // 8, "big")
    return base64.urlsafe_b64encode(data).decode("ascii").rstrip("=")


def _b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).decode("ascii").rstrip("=")


def generate_rsa_key_pair() -> rsa.RSAPrivateKey:
    return rsa.generate_private_key(public_exponent=65537, key_size=2048)


def private_key_to_pkcs8_pem(private_key: rsa.RSAPrivateKey, passphrase: str | None = None) -> str:
    encryption = (
        serialization.BestAvailableEncryption(passphrase.encode("utf-8"))
        if passphrase
        else serialization.NoEncryption()
    )
    return private_key.private_bytes(
        encoding=serialization.Encoding.PEM,
        format=serialization.PrivateFormat.PKCS8,
        encryption_algorithm=encryption,
    ).decode("ascii")


def public_key_to_jwks(private_key: rsa.RSAPrivateKey, kid: str = DEFAULT_OSS_KID) -> dict[str, Any]:
    public_numbers = private_key.public_key().public_numbers()
    return {
        "keys": [
            {
                "kty": "RSA",
                "kid": kid,
                "use": "sig",
                "alg": "RS256",
                "n": _b64url_uint(public_numbers.n),
                "e": _b64url_uint(public_numbers.e),
            }
        ]
    }


def ensure_oss_keys(private_key_path: Path, jwks_path: Path, kid: str = DEFAULT_OSS_KID) -> None:
    if private_key_path.exists() and jwks_path.exists():
        return

    private_key_path.parent.mkdir(parents=True, exist_ok=True)
    private_key = generate_rsa_key_pair()
    private_key_path.write_text(private_key_to_pkcs8_pem(private_key), encoding="utf-8")
    jwks_path.write_text(
        json.dumps(public_key_to_jwks(private_key, kid), indent=2) + "\n",
        encoding="utf-8",
    )


def ensure_credential_keys(
    private_key_path: Path,
    jwks_path: Path,
    kid: str = DEFAULT_CREDENTIAL_KID,
    passphrase: str = DEFAULT_CREDENTIAL_PASSPHRASE,
) -> None:
    if private_key_path.exists() and jwks_path.exists():
        return

    private_key_path.parent.mkdir(parents=True, exist_ok=True)
    private_key = generate_rsa_key_pair()
    private_key_path.write_text(private_key_to_pkcs8_pem(private_key, passphrase), encoding="utf-8")
    jwks_path.write_text(
        json.dumps(public_key_to_jwks(private_key, kid), indent=2) + "\n",
        encoding="utf-8",
    )


def load_private_key(private_key_path: Path, passphrase: str | None = None) -> rsa.RSAPrivateKey:
    data = private_key_path.read_bytes()
    private_key = serialization.load_pem_private_key(
        data,
        password=passphrase.encode("utf-8") if passphrase else None,
    )
    if not isinstance(private_key, rsa.RSAPrivateKey):
        raise ValueError(f"{private_key_path} is not an RSA private key")
    return private_key


def generate_access_token(
    *,
    secret: str = DEFAULT_JWT_SECRET,
    issuer: str = DEFAULT_JWT_ISSUER,
    user_id: int = 1,
    username: str = "oss_e2e",
    role: str = "USER",
    ttl_seconds: int = 3600,
) -> str:
    iat = int(time.time())
    payload = {
        "iss": issuer,
        "sub": str(user_id),
        "userId": user_id,
        "username": username,
        "role": role,
        "type": "ACCESS",
        "iat": iat,
        "exp": iat + ttl_seconds,
    }
    return jwt.encode(payload, secret, algorithm="HS256")


def generate_write_token(
    *,
    private_key_path: Path,
    issuer: str = DEFAULT_OSS_ISSUER,
    kid: str = DEFAULT_OSS_KID,
    bucket: str,
    key: str,
    action: str = "oss:PutObject",
    ttl_seconds: int = 300,
    passphrase: str | None = None,
) -> str:
    iat = int(time.time())
    payload = {
        "iss": issuer,
        "sub": "user:e2e",
        "jti": str(uuid.uuid4()),
        "aud": "meow-oss",
        "action": action,
        "bucket": bucket,
        "key": key,
        "purpose": "e2e_oss_delete" if action == "oss:DeleteObject" else "e2e_oss_put",
        "iat": iat,
        "exp": iat + ttl_seconds,
    }
    private_key = load_private_key(private_key_path, passphrase=passphrase)
    return jwt.encode(payload, private_key, algorithm="RS256", headers={"kid": kid})


def generate_private_read_sign(
    *,
    secret: str = DEFAULT_STORAGE_TOKEN_SECRET,
    bucket: str,
    key: str,
    expires: int,
) -> str:
    payload = f"r:{bucket}:{key}:{expires}".encode("utf-8")
    signature = hmac.new(secret.encode("utf-8"), payload, hashlib.sha256).digest()
    return _b64url(signature)


def main() -> int:
    import argparse

    parser = argparse.ArgumentParser(description="Generate e2e OSS keys and tokens.")
    sub = parser.add_subparsers(dest="command", required=True)

    gen = sub.add_parser("gen-keys")
    gen.add_argument("--private-out", required=True)
    gen.add_argument("--jwks-out", required=True)
    gen.add_argument("--kid", default=DEFAULT_OSS_KID)
    gen.add_argument("--passphrase", default=None)

    access = sub.add_parser("access-token")
    access.add_argument("--secret", default=DEFAULT_JWT_SECRET)
    access.add_argument("--issuer", default=DEFAULT_JWT_ISSUER)
    access.add_argument("--user-id", type=int, default=1)
    access.add_argument("--username", default="oss_e2e")
    access.add_argument("--role", default="USER")
    access.add_argument("--ttl", type=int, default=3600)

    write = sub.add_parser("write-token")
    write.add_argument("--private-key", required=True)
    write.add_argument("--issuer", default=DEFAULT_OSS_ISSUER)
    write.add_argument("--kid", default=DEFAULT_OSS_KID)
    write.add_argument("--bucket", required=True)
    write.add_argument("--key", required=True)
    write.add_argument("--action", default="oss:PutObject")
    write.add_argument("--ttl", type=int, default=300)
    write.add_argument("--passphrase", default=None)

    sign = sub.add_parser("read-sign")
    sign.add_argument("--secret", default=DEFAULT_STORAGE_TOKEN_SECRET)
    sign.add_argument("--bucket", required=True)
    sign.add_argument("--key", required=True)
    sign.add_argument("--expires", type=int, required=True)

    args = parser.parse_args()
    if args.command == "gen-keys":
        private_path = Path(args.private_out)
        jwks_path = Path(args.jwks_out)
        private_path.parent.mkdir(parents=True, exist_ok=True)
        private_key = generate_rsa_key_pair()
        private_path.write_text(private_key_to_pkcs8_pem(private_key, args.passphrase), encoding="utf-8")
        jwks_path.write_text(json.dumps(public_key_to_jwks(private_key, args.kid), indent=2) + "\n", encoding="utf-8")
        print("OK")
    elif args.command == "access-token":
        print(
            generate_access_token(
                secret=args.secret,
                issuer=args.issuer,
                user_id=args.user_id,
                username=args.username,
                role=args.role,
                ttl_seconds=args.ttl,
            )
        )
    elif args.command == "write-token":
        print(
            generate_write_token(
                private_key_path=Path(args.private_key),
                issuer=args.issuer,
                kid=args.kid,
                bucket=args.bucket,
                key=args.key,
                action=args.action,
                ttl_seconds=args.ttl,
                passphrase=args.passphrase,
            )
        )
    elif args.command == "read-sign":
        print(
            generate_private_read_sign(
                secret=args.secret,
                bucket=args.bucket,
                key=args.key,
                expires=args.expires,
            )
        )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
