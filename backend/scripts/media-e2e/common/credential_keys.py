from __future__ import annotations

import base64
import json
import shutil
import subprocess
from pathlib import Path
from typing import Any


DEFAULT_CREDENTIAL_ISSUER = "meow-oss-e2e"
DEFAULT_CREDENTIAL_KID = "e2e-credential-key-1"
DEFAULT_CREDENTIAL_PASSPHRASE = "MeowE2eCredentialPassphrase123!"
DEFAULT_MEDIA_INTERNAL_ISSUER = "meow-media-e2e"
DEFAULT_MEDIA_INTERNAL_AUDIENCE = "meow-oss-internal"
DEFAULT_MEDIA_INTERNAL_KID = "e2e-media-internal-key-1"
DEFAULT_JWT_ISSUER = "meow-server-e2e"
DEFAULT_JWT_SECRET = "TestSecretKeyForJwtNeedsAtLeast32Chars123456"
DEFAULT_STORAGE_TOKEN_SECRET = "TestStorageTokenSecretNeedsAtLeast32Chars123"


def _b64url_uint(value: int) -> str:
    data = value.to_bytes((value.bit_length() + 7) // 8, "big")
    return base64.urlsafe_b64encode(data).decode("ascii").rstrip("=")


def public_numbers_to_jwks(modulus: int, exponent: int, kid: str) -> dict[str, Any]:
    return {
        "keys": [
            {
                "kty": "RSA",
                "kid": kid,
                "use": "sig",
                "alg": "RS256",
                "n": _b64url_uint(modulus),
                "e": _b64url_uint(exponent),
            }
        ]
    }


def ensure_credential_keys(private_key_path: Path, jwks_path: Path) -> None:
    if private_key_path.exists() and jwks_path.exists():
        return
    try:
        ensure_credential_keys_with_cryptography(private_key_path, jwks_path)
    except ModuleNotFoundError as exc:
        if exc.name != "cryptography":
            raise
        ensure_credential_keys_with_openssl(private_key_path, jwks_path)


def ensure_media_internal_keys(private_key_path: Path, jwks_path: Path) -> None:
    if private_key_path.exists() and jwks_path.exists():
        return
    try:
        ensure_plain_rsa_keys_with_cryptography(private_key_path, jwks_path, DEFAULT_MEDIA_INTERNAL_KID)
    except ModuleNotFoundError as exc:
        if exc.name != "cryptography":
            raise
        ensure_plain_rsa_keys_with_openssl(private_key_path, jwks_path, DEFAULT_MEDIA_INTERNAL_KID)


def ensure_credential_keys_with_cryptography(private_key_path: Path, jwks_path: Path) -> None:
    from cryptography.hazmat.primitives import serialization
    from cryptography.hazmat.primitives.asymmetric import rsa

    private_key_path.parent.mkdir(parents=True, exist_ok=True)
    private_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    private_key_path.write_text(
        private_key.private_bytes(
            encoding=serialization.Encoding.PEM,
            format=serialization.PrivateFormat.PKCS8,
            encryption_algorithm=serialization.BestAvailableEncryption(DEFAULT_CREDENTIAL_PASSPHRASE.encode("utf-8")),
        ).decode("ascii"),
        encoding="utf-8",
    )
    numbers = private_key.public_key().public_numbers()
    jwks_path.write_text(
        json.dumps(public_numbers_to_jwks(numbers.n, numbers.e, DEFAULT_CREDENTIAL_KID), indent=2) + "\n",
        encoding="utf-8",
    )


def ensure_plain_rsa_keys_with_cryptography(private_key_path: Path, jwks_path: Path, kid: str) -> None:
    from cryptography.hazmat.primitives import serialization
    from cryptography.hazmat.primitives.asymmetric import rsa

    private_key_path.parent.mkdir(parents=True, exist_ok=True)
    private_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    private_key_path.write_text(
        private_key.private_bytes(
            encoding=serialization.Encoding.PEM,
            format=serialization.PrivateFormat.PKCS8,
            encryption_algorithm=serialization.NoEncryption(),
        ).decode("ascii"),
        encoding="utf-8",
    )
    numbers = private_key.public_key().public_numbers()
    jwks_path.write_text(
        json.dumps(public_numbers_to_jwks(numbers.n, numbers.e, kid), indent=2) + "\n",
        encoding="utf-8",
    )


def ensure_credential_keys_with_openssl(private_key_path: Path, jwks_path: Path) -> None:
    openssl = shutil.which("openssl")
    if not openssl:
        raise RuntimeError(
            "Missing Python dependency 'cryptography' and no openssl executable was found. "
            "Install backend/scripts/e2e/requirements.txt or openssl."
        )
    private_key_path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        [
            openssl,
            "genpkey",
            "-algorithm",
            "RSA",
            "-pkeyopt",
            "rsa_keygen_bits:2048",
            "-aes-256-cbc",
            "-pass",
            f"pass:{DEFAULT_CREDENTIAL_PASSPHRASE}",
            "-out",
            str(private_key_path),
        ],
        check=True,
        capture_output=True,
        text=True,
    )
    public_der = subprocess.run(
        [
            openssl,
            "rsa",
            "-in",
            str(private_key_path),
            "-passin",
            f"pass:{DEFAULT_CREDENTIAL_PASSPHRASE}",
            "-pubout",
            "-outform",
            "DER",
        ],
        check=True,
        capture_output=True,
    ).stdout
    modulus, exponent = parse_subject_public_key_info(public_der)
    jwks_path.write_text(
        json.dumps(public_numbers_to_jwks(modulus, exponent, DEFAULT_CREDENTIAL_KID), indent=2) + "\n",
        encoding="utf-8",
    )


def ensure_plain_rsa_keys_with_openssl(private_key_path: Path, jwks_path: Path, kid: str) -> None:
    openssl = shutil.which("openssl")
    if not openssl:
        raise RuntimeError(
            "Missing Python dependency 'cryptography' and no openssl executable was found. "
            "Install backend/scripts/e2e/requirements.txt or openssl."
        )
    private_key_path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        [
            openssl,
            "genpkey",
            "-algorithm",
            "RSA",
            "-pkeyopt",
            "rsa_keygen_bits:2048",
            "-out",
            str(private_key_path),
        ],
        check=True,
        capture_output=True,
        text=True,
    )
    public_der = subprocess.run(
        [openssl, "rsa", "-in", str(private_key_path), "-pubout", "-outform", "DER"],
        check=True,
        capture_output=True,
    ).stdout
    modulus, exponent = parse_subject_public_key_info(public_der)
    jwks_path.write_text(
        json.dumps(public_numbers_to_jwks(modulus, exponent, kid), indent=2) + "\n",
        encoding="utf-8",
    )


def parse_subject_public_key_info(data: bytes) -> tuple[int, int]:
    reader = DerReader(data)
    with reader.sequence() as spki:
        spki.read_any()
        bit_string = spki.read(0x03)
    if not bit_string or bit_string[0] != 0:
        raise ValueError("Unsupported RSA public key BIT STRING")
    rsa = DerReader(bit_string[1:])
    with rsa.sequence() as rsa_key:
        modulus = int.from_bytes(rsa_key.read(0x02), "big", signed=False)
        exponent = int.from_bytes(rsa_key.read(0x02), "big", signed=False)
    return modulus, exponent


class DerReader:
    def __init__(self, data: bytes):
        self.data = data
        self.offset = 0

    def read(self, expected_tag: int) -> bytes:
        tag, value = self.read_tlv()
        if tag != expected_tag:
            raise ValueError(f"Unexpected DER tag: expected=0x{expected_tag:02x} actual=0x{tag:02x}")
        return value

    def read_any(self) -> tuple[int, bytes]:
        return self.read_tlv()

    def read_tlv(self) -> tuple[int, bytes]:
        if self.offset >= len(self.data):
            raise ValueError("Unexpected end of DER")
        tag = self.data[self.offset]
        self.offset += 1
        length = self.read_length()
        value = self.data[self.offset:self.offset + length]
        if len(value) != length:
            raise ValueError("Truncated DER value")
        self.offset += length
        return tag, value

    def read_length(self) -> int:
        first = self.data[self.offset]
        self.offset += 1
        if first < 0x80:
            return first
        count = first & 0x7F
        if count == 0 or count > 4:
            raise ValueError("Unsupported DER length")
        value = int.from_bytes(self.data[self.offset:self.offset + count], "big")
        self.offset += count
        return value

    def sequence(self):
        tag, value = self.read_tlv()
        if tag != 0x30:
            raise ValueError(f"Expected DER sequence, got tag=0x{tag:02x}")
        return DerReaderContext(DerReader(value))


class DerReaderContext:
    def __init__(self, reader: DerReader):
        self.reader = reader

    def __enter__(self) -> DerReader:
        return self.reader

    def __exit__(self, exc_type, exc, tb) -> None:
        if exc_type is None and self.reader.offset != len(self.reader.data):
            raise ValueError("Trailing DER data")
