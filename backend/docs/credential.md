# Credential Design

Source-oriented notes live in [backend/src/main/kotlin/com/meow/credential/README.md](../src/main/kotlin/com/meow/credential/README.md).

`credential` is an internal resource credential signing module. It is not a user authentication center and does not expose an HTTP API.

## Responsibilities

Credential is responsible for:

1. Loading the credential RSA private key.
2. Decrypting encrypted PKCS#8 private keys with `MEOW_CREDENTIAL_PRIVATE_KEY_PASSPHRASE`.
3. Managing signing `kid`.
4. Signing scoped resource credentials only after a business module has validated identity, ownership, purpose, bucket, and key.

Credential is not responsible for:

1. User login or user JWT migration.
2. Business authorization decisions.
3. Private read URL signing.
4. Object storage operations.

## Boundary

```text
API main service / business module
  -> validates user, resource ownership, purpose, bucket, key
  -> calls CredentialService.issueResourceCredential(...)
  -> receives RS256 JWT

OSS data plane
  -> receives X-Write-Token
  -> verifies issuer, audience, signature, expiration, action, bucket, key through JWKS
  -> performs object operation
```

The generic OSS signing endpoints have been removed:

```text
POST /file/{bucket}/{key}?tokenWrite=1
POST /file/{bucket}/{key}?signRead=1
```

`CredentialService` must not be reachable through any external HTTP path that allows a caller to choose arbitrary `bucket/key`.

## Configuration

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

Clock skew is configured only on the verifier side:

```yaml
meow:
  storage:
    auth:
      clock-skew-seconds: ${MEOW_OSS_WRITE_TOKEN_CLOCK_SKEW_SECONDS:5}
```

Supported private key formats:

1. `-----BEGIN PRIVATE KEY-----`
2. `-----BEGIN ENCRYPTED PRIVATE KEY-----`

Traditional PKCS#1 `-----BEGIN RSA PRIVATE KEY-----` is not supported. Convert it to PKCS#8 before use.

## Claims

Credential tokens include `jti` and scoped resource claims:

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

Allowed `action` values are `oss:PutObject` and `oss:DeleteObject`. Allowed `audience` is `meow-oss`. Allowed `purpose` values are `upload_source_video`, `upload_cover`, `media_output_write`, `e2e_oss_put`, and `e2e_oss_delete`. `subject` should identify the real actor, such as `user:{id}`, `service:{name}`, or `media-task:{id}`.
