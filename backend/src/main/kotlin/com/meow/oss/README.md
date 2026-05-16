# OSS Module

The OSS module is the object-storage data plane. It stores, reads, deletes, deduplicates, streams, and garbage-collects objects. It does not issue resource credentials.

## Boundary

OSS does:

1. Accept object data-plane requests.
2. Verify `X-Write-Token` through JWKS.
3. Verify private read HMAC signatures through internal `PrivateReadUrlSigner`.
4. Check token/sign scope against the current `bucket/key`.
5. Execute object storage, multipart, metadata, range read, delete, and GC operations.

OSS does not:

1. Call `CredentialService` to issue write tokens.
2. Expose a generic write-token signing endpoint.
3. Expose a generic private-read signing endpoint.
4. Decide business ownership of media, users, or API resources.

Removed endpoints:

```text
POST /file/{bucket}/{key}?tokenWrite=1
POST /file/{bucket}/{key}?signRead=1
```

Business modules must validate user, resource ownership, purpose, bucket, and key, then call credential internally when a resource credential is needed.

## Data-Plane Endpoints

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| PUT | `/file/{bucket}/{key}` | Bearer + `X-Write-Token` with `oss:PutObject` | Upload small object |
| POST | `/file/{bucket}/{key}?uploads=1` | Bearer + `X-Write-Token` with `oss:PutObject` | Initiate multipart upload |
| PUT | `/file/{bucket}/{key}?uploadId=...&partNumber=...` | Bearer + `X-Write-Token` with `oss:PutObject` | Upload multipart part |
| POST | `/file/{bucket}/{key}?uploadId=...&complete=1` | Bearer + `X-Write-Token` with `oss:PutObject` | Complete multipart upload |
| GET | `/file/{bucket}/{key}?uploadId=...&parts=1` | Bearer + `X-Write-Token` with `oss:PutObject` | List uploaded parts |
| GET | `/file/{bucket}/{key}` | public or private read sign | Read object |
| HEAD | `/file/{bucket}/{key}` | public or private read sign | Read object headers |
| GET | `/file/{bucket}/{key}?meta=1` | public or private read sign | Read object metadata |
| DELETE | `/file/{bucket}/{key}` | Bearer + `X-Write-Token` with `oss:DeleteObject` | Delete object |

`oss:PutObject` tokens cannot delete objects. `oss:DeleteObject` tokens cannot upload objects.

## Write Token Verification

OSS verifies resource JWTs using `OssWriteTokenVerifier`.

Required checks:

1. issuer
2. audience
3. signature
4. expiration
5. `action`
6. `bucket`
7. `key`

Expected actions:

```text
PUT /file/**                       -> oss:PutObject
POST /file/**?uploads=1            -> oss:PutObject
PUT /file/**?uploadId&partNumber   -> oss:PutObject
POST /file/**?uploadId&complete=1  -> oss:PutObject
GET /file/**?uploadId&parts=1      -> oss:PutObject
DELETE /file/**                    -> oss:DeleteObject
```

Tokens are issued outside OSS by business modules through internal credential service calls. A token should include `jti` and a real `sub`, for example `user:{id}`, `service:{name}`, or `media-task:{id}`.

## Private Read Signatures

Private objects require:

```text
GET /file/private/{key}?expires=<epochSecond>&sign=<hmac>
```

`PrivateReadUrlSigner` is an internal OSS HMAC signer/verifier backed by `MEOW_STORAGE_TOKEN_SECRET`. It is not part of credential and does not expose HTTP signing APIs.

## Configuration

```yaml
meow:
  storage:
    local:
      base-path: ${MEOW_STORAGE_BASE_PATH:./data/storage}
      temp-path: ${MEOW_STORAGE_TEMP_PATH:./data/temp}
      token-secret: ${MEOW_STORAGE_TOKEN_SECRET:ReplaceThisWithAtLeast32CharsStorageTokenSecret}
      write-token-expire-seconds: ${MEOW_STORAGE_WRITE_TOKEN_EXPIRE_SECONDS:900}
      read-sign-expire-seconds: ${MEOW_STORAGE_READ_SIGN_EXPIRE_SECONDS:300}
    auth:
      issuer: ${MEOW_OSS_WRITE_TOKEN_ISSUER:${MEOW_CREDENTIAL_ISSUER:meow-credential}}
      audience: ${MEOW_OSS_WRITE_TOKEN_AUDIENCE:meow-oss}
      jwks-url: ${MEOW_OSS_WRITE_TOKEN_JWKS_URL:}
      jwks-cache-seconds: ${MEOW_OSS_WRITE_TOKEN_JWKS_CACHE_SECONDS:300}
      jwks-connect-timeout-millis: ${MEOW_OSS_WRITE_TOKEN_JWKS_CONNECT_TIMEOUT_MILLIS:3000}
      jwks-read-timeout-millis: ${MEOW_OSS_WRITE_TOKEN_JWKS_READ_TIMEOUT_MILLIS:3000}
      clock-skew-seconds: ${MEOW_OSS_WRITE_TOKEN_CLOCK_SKEW_SECONDS:5}
```

`jwks-cache-seconds` is clamped to `5..86400` seconds. JWKS HTTP loading uses connection and read timeouts.

## Storage Behavior

1. Object metadata is stored in the storage database.
2. File content is stored by SHA-256 hash and deduplicated across object keys.
3. Multipart completion writes a manifest instead of merging large files.
4. Range reads stream either a single file or manifest parts.
5. GC removes expired multipart uploads, unreferenced parts, unreferenced manifests, and unreferenced object-part rows.
6. Controllers reject dangerous raw encodings and services validate decoded path segments.
