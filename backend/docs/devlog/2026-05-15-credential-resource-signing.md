# 2026-05-15 - Credential Resource Signing Migration

## Summary

Credential is the internal RS256 resource credential signer. The corrected boundary is:

```text
business module authorizes resource scope -> CredentialService signs
OSS data plane verifies token/sign -> OSS performs object operation
```

Credential has no public HTTP API, and OSS no longer exposes generic signing endpoints.

## Changes

1. Added `CredentialService.issueResourceCredential(...)` as the internal signing interface.
2. Added encrypted and unencrypted PKCS#8 private-key loading.
3. Added `jti` to issued resource credentials.
4. Added allowlists for `action` and `audience`.
5. Removed credential clock-skew config; skew belongs to OSS verifier config.
6. Added `OssWriteTokenVerifier.verifyToken(bucket, key, token, expectedAction)`.
7. Added `PrivateReadUrlSigner` as an internal OSS HMAC signer/verifier.
8. Removed `POST /file/{bucket}/{key}?tokenWrite=1`.
9. Removed `POST /file/{bucket}/{key}?signRead=1`.
10. Removed OSS service dependency on `CredentialService` signing.
11. Changed DELETE to require `oss:DeleteObject`; `oss:PutObject` can no longer delete objects.
12. Added JWKS HTTP connect/read timeouts and clamped JWKS cache TTL to `5..86400`.
13. Updated e2e scripts to generate write/delete tokens and private read signs locally.

## Configuration

Credential signing config:

1. `MEOW_CREDENTIAL_ISSUER`
2. `MEOW_CREDENTIAL_KEY_ID`
3. `MEOW_CREDENTIAL_PRIVATE_KEY_PEM`
4. `MEOW_CREDENTIAL_PRIVATE_KEY_PASSPHRASE`
5. `MEOW_CREDENTIAL_DEFAULT_EXPIRE_SECONDS`
6. `MEOW_CREDENTIAL_MIN_EXPIRE_SECONDS`
7. `MEOW_CREDENTIAL_MAX_EXPIRE_SECONDS`

OSS verifier config:

1. `MEOW_OSS_WRITE_TOKEN_ISSUER`
2. `MEOW_OSS_WRITE_TOKEN_AUDIENCE`
3. `MEOW_OSS_WRITE_TOKEN_JWKS_URL`
4. `MEOW_OSS_WRITE_TOKEN_JWKS_CACHE_SECONDS`
5. `MEOW_OSS_WRITE_TOKEN_JWKS_CONNECT_TIMEOUT_MILLIS`
6. `MEOW_OSS_WRITE_TOKEN_JWKS_READ_TIMEOUT_MILLIS`
7. `MEOW_OSS_WRITE_TOKEN_CLOCK_SKEW_SECONDS`

Private keys support PKCS#8 only: `BEGIN PRIVATE KEY` and `BEGIN ENCRYPTED PRIVATE KEY`. Traditional PKCS#1 `BEGIN RSA PRIVATE KEY` is not supported.

## Verification

`.\mvnw.cmd test` passed after the boundary correction. Full stress and e2e verification should be run before merge.
