# Credential Module

`credential` is an internal resource credential signing module. It is not the login system, not a user JWT issuer, and not an HTTP API surface.

## Responsibility

Credential does:

1. Load the credential RSA private key.
2. Support unencrypted PKCS#8 private keys.
3. Support encrypted PKCS#8 private keys with passphrase decryption.
4. Manage the signing `kid`.
5. Issue scoped RS256 JWT resource credentials after a business module has already authorized the resource scope.

Credential does not:

1. Register, login, refresh, or logout users.
2. Replace `auth` or `JwtTokenProvider`.
3. Decide whether a user has business permission.
4. Decide whether a `bucket/key/purpose` is valid for a business workflow.
5. Sign or verify private read URLs.
6. Expose any standalone HTTP API.

User login still uses `auth` + `JwtTokenProvider` with HS256 user JWTs.

## Internal API

The first version exposes only an internal Spring Service:

```kotlin
interface CredentialService {
    fun issueResourceCredential(request: IssueResourceCredentialRequest): SignedCredentialResponse
}
```

`CredentialService` validates basic fields, TTL, action allowlist, audience allowlist, purpose allowlist, and signs the token. The caller must already have checked user identity, resource ownership, purpose, and path.

Allowed values:

1. `action`: `oss:PutObject`, `oss:DeleteObject`
2. `audience`: `meow-oss`
3. `purpose`: `upload_source_video`, `upload_cover`, `media_output_write`, `e2e_oss_put`, `e2e_oss_delete`

`subject` should be a real caller or actor, such as `user:{id}`, `service:{name}`, or `media-task:{id}`. Do not use a fixed placeholder subject for production issuance.

## Runtime Boundary

Expected call chain:

```text
API main service / business module
  -> validates user, business permission, bucket, key, purpose
  -> calls CredentialService.issueResourceCredential(...)
  -> receives RS256 JWT

OSS data plane
  -> receives X-Write-Token
  -> verifies via JWKS public key
  -> checks issuer, audience, signature, expiration, action, bucket, key
  -> performs object operation
```

Removed HTTP signing endpoints:

```text
POST /file/{bucket}/{key}?tokenWrite=1
POST /file/{bucket}/{key}?signRead=1
```

No external caller can provide arbitrary `bucket/key` to OSS and receive a write token or read signature. Private read URL signing is handled by OSS internal `PrivateReadUrlSigner` with `MEOW_STORAGE_TOKEN_SECRET`; it is not part of credential and is not exposed as a signing endpoint.

## Configuration

Signing-side configuration:

```yaml
meow:
  credential:
    issuer: ${MEOW_CREDENTIAL_ISSUER:meow-credential}
    key-id: ${MEOW_CREDENTIAL_KEY_ID:credential-key-1}
    private-key-pem: ${MEOW_CREDENTIAL_PRIVATE_KEY_PEM:}
    private-key-passphrase: ${MEOW_CREDENTIAL_PRIVATE_KEY_PASSPHRASE:}
    default-expire-seconds: ${MEOW_CREDENTIAL_DEFAULT_EXPIRE_SECONDS:900}
    min-expire-seconds: ${MEOW_CREDENTIAL_MIN_EXPIRE_SECONDS:30}
    max-expire-seconds: ${MEOW_CREDENTIAL_MAX_EXPIRE_SECONDS:604800}
```

Clock skew is a verifier concern and remains under `meow.storage.auth.clock-skew-seconds`.

`private-key-pem` can be:

1. PEM text.
2. `file:/path/to/private.pem`.
3. A normal local file path.

Supported private key formats:

1. Unencrypted PKCS#8: `-----BEGIN PRIVATE KEY-----`
2. Encrypted PKCS#8: `-----BEGIN ENCRYPTED PRIVATE KEY-----`

Traditional PKCS#1 `-----BEGIN RSA PRIVATE KEY-----` is not supported. Convert OpenSSL traditional RSA keys to PKCS#8 before configuring them.

## Token Shape

Credential resource tokens use RS256.

Header:

```json
{
  "alg": "RS256",
  "kid": "<meow.credential.key-id>"
}
```

Claims:

```json
{
  "iss": "meow-credential",
  "sub": "user:123",
  "jti": "4f0f1e1f-1111-4222-8333-abcdefabcdef",
  "aud": "meow-oss",
  "action": "oss:PutObject",
  "bucket": "public",
  "key": "video/source.mp4",
  "purpose": "upload_source_video",
  "iat": 1760000000,
  "exp": 1760000900
}
```

The first version supports exact `bucket` + `key` scopes only. Prefix scopes are intentionally not implemented.
