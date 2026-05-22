# OSS 模块

代码位置：`src/main/kotlin/com/meow/oss`

用途：对象存储数据面。负责对象上传、读取、删除、去重、multipart、range read、metadata、GC、write token 验签和 private read sign 验签。

OSS 不签发资源凭据。

## HTTP API

| 方法 | 路径 | 鉴权 | 用途 |
| --- | --- | --- | --- |
| PUT | `/file/{bucket}/{key}` | `Authorization: Bearer <writeToken>`，action=`oss:PutObject` | 上传小对象 |
| POST | `/file/{bucket}/{key}?uploads=1` | `Authorization: Bearer <writeToken>`，action=`oss:PutObject` | 初始化 multipart upload |
| PUT | `/file/{bucket}/{key}?uploadId=...&partNumber=...` | `Authorization: Bearer <writeToken>`，action=`oss:PutObject` | 上传分片 |
| POST | `/file/{bucket}/{key}?uploadId=...&complete=1` | `Authorization: Bearer <writeToken>`，action=`oss:PutObject` | 完成 multipart upload |
| GET | `/file/{bucket}/{key}?uploadId=...&parts=1` | `Authorization: Bearer <writeToken>`，action=`oss:PutObject` | 查询已上传分片 |
| GET | `/file/{bucket}/{key}` | public 免签；private 需要 `expires + sign` | 读取对象，支持 Range |
| HEAD | `/file/{bucket}/{key}` | public 免签；private 需要 `expires + sign` | 读取对象头 |
| GET | `/file/{bucket}/{key}?meta=1` | public 免签；private 需要 `expires + sign` | 读取对象元数据 |
| DELETE | `/file/{bucket}/{key}` | `Authorization: Bearer <writeToken>`，action=`oss:DeleteObject` | 删除对象 |
| PUT | `/internal/file/{bucket}/{key}` | `Authorization: Bearer <media-internal-jwt>`，action=`oss:PutObject` | 内部上传小对象 |
| POST | `/internal/file/{bucket}/{key}?uploads=1` | `Authorization: Bearer <media-internal-jwt>`，action=`oss:PutObject` | 内部初始化 multipart upload |
| PUT | `/internal/file/{bucket}/{key}?uploadId=...&partNumber=...` | `Authorization: Bearer <media-internal-jwt>`，action=`oss:PutObject` | 内部分片上传 |
| POST | `/internal/file/{bucket}/{key}?uploadId=...&complete=1` | `Authorization: Bearer <media-internal-jwt>`，action=`oss:PutObject` | 内部完成 multipart upload |
| GET | `/internal/file/{bucket}/{key}?uploadId=...&parts=1` | `Authorization: Bearer <media-internal-jwt>`，action=`oss:PutObject` | 内部查询上传分片 |
| GET | `/internal/file/{bucket}/{key}` | `Authorization: Bearer <media-internal-jwt>`，action=`oss:GetObject` | 内部读取对象 |
| HEAD | `/internal/file/{bucket}/{key}` | `Authorization: Bearer <media-internal-jwt>`，action=`oss:GetObject` | 内部读取对象头 |
| GET | `/internal/file/{bucket}/{key}?meta=1` | `Authorization: Bearer <media-internal-jwt>`，action=`oss:GetObject` | 内部读取对象元数据 |
| DELETE | `/internal/file/{bucket}/{key}` | `Authorization: Bearer <media-internal-jwt>`，action=`oss:DeleteObject` | 内部删除对象 |
| POST | `/api/storage/admin/gc` | 登录态 + 管理员权限 | 手动执行 GC |

已删除且禁止恢复：

```text
POST /file/{bucket}/{key}?tokenWrite=1
POST /file/{bucket}/{key}?signRead=1
```

## StorageService

内部数据面接口：

```kotlin
StorageService.putObject(bucket, key, inputStream, contentType, size)
StorageService.getObjectMeta(bucket, key)
StorageService.writeObjectRange(bucket, key, start, end, outputStream)
StorageService.deleteObject(bucket, key)
StorageService.initiateMultipartUpload(bucket, key, contentType, totalSize, fileHash)
StorageService.uploadPart(bucket, key, uploadId, partNumber, inputStream)
StorageService.completeMultipartUpload(bucket, key, uploadId)
StorageService.getMultipartUploadParts(bucket, key, uploadId, includePartHash)
StorageService.runGarbageCollector()
```

`StorageService` 不签发 write token，不签发 private read URL。

## Internal Media Access

1. `/internal/file/{bucket}/**` 是内部数据面入口，复用现有 `StorageController + StorageService`。
2. internal 数据面不签发 write token。
3. internal 数据面不签发 private read sign。
4. internal 数据面不使用用户登录 JWT。
5. internal 数据面使用 Media internal JWT。
6. Media internal JWT 由 Media 专用私钥签发，OSS 通过 `meow.storage.internal-auth.jwks-url` 提供的 Media JWKS 验签。
7. `/file/**` 公开数据面逻辑保持不变。
8. internal 数据面不接受 `X-Write-Token` 代替 Bearer token。
9. internal 数据面不接受 private read sign（`expires + sign`）代替 Bearer token。
10. 后续可在该模型上继续扩展 UDS 传输层；当前仅实现 internal token 访问模型。

## Write Token 验签

组件：`OssWriteTokenVerifier`

请求头：

```text
Authorization: Bearer <RS256 resource credential>
```

验签内容：

1. `kid` 对应 JWKS 公钥。
2. issuer。
3. audience。
4. signature。
5. expiration。
6. `action`。
7. `bucket`。
8. `key`。

action 语义：

```text
PUT /file/**                      -> oss:PutObject
POST /file/**?uploads=1           -> oss:PutObject
PUT /file/**?uploadId&partNumber  -> oss:PutObject
POST /file/**?uploadId&complete   -> oss:PutObject
GET /file/**?uploadId&parts       -> oss:PutObject
DELETE /file/**                   -> oss:DeleteObject
```

`oss:PutObject` 不能删除对象。`oss:DeleteObject` 不能上传对象。

## Private Read Sign

组件：`PrivateReadUrlSigner`

private bucket 读取必须带：

```text
GET /file/private/{key}?expires=<epochSecond>&sign=<hmac>
```

规则：

1. public bucket 读取不需要 `sign`。
2. private bucket 读取必须提供未过期 `expires` 和匹配 `bucket/key/expires` 的 HMAC。
3. HMAC 使用 `meow.storage.local.token-secret`。
4. `PrivateReadUrlSigner` 是 OSS 内部组件，不属于 credential。
5. OSS 不提供任意 key 的 read sign HTTP 签发入口。

## 配置

本地存储：

```yaml
meow:
  storage:
    local:
      base-path: ${MEOW_STORAGE_BASE_PATH:./data/storage}
      temp-path: ${MEOW_STORAGE_TEMP_PATH:./data/temp}
      token-secret: ${MEOW_STORAGE_TOKEN_SECRET:ReplaceThisWithAtLeast32CharsStorageTokenSecret}
      write-token-expire-seconds: ${MEOW_STORAGE_WRITE_TOKEN_EXPIRE_SECONDS:900}
      read-sign-expire-seconds: ${MEOW_STORAGE_READ_SIGN_EXPIRE_SECONDS:300}
      multipart-part-size: 104857600
      multipart-min-part-size: 104857600
      multipart-max-part-count: 10000
      gc-enabled: true
```

write token 验签：

```yaml
meow:
  storage:
    auth:
      issuer: ${MEOW_OSS_WRITE_TOKEN_ISSUER:${MEOW_CREDENTIAL_ISSUER:meow-credential}}
      audience: ${MEOW_OSS_WRITE_TOKEN_AUDIENCE:meow-oss}
      jwks-url: ${MEOW_OSS_WRITE_TOKEN_JWKS_URL:}
      jwks-cache-seconds: ${MEOW_OSS_WRITE_TOKEN_JWKS_CACHE_SECONDS:300}
      jwks-connect-timeout-millis: ${MEOW_OSS_WRITE_TOKEN_JWKS_CONNECT_TIMEOUT_MILLIS:3000}
      jwks-read-timeout-millis: ${MEOW_OSS_WRITE_TOKEN_JWKS_READ_TIMEOUT_MILLIS:3000}
      clock-skew-seconds: ${MEOW_OSS_WRITE_TOKEN_CLOCK_SKEW_SECONDS:5}
```

`jwks-cache-seconds` 会被限制在 `5..86400` 秒。HTTP JWKS 拉取有连接超时和读取超时。

## 存储行为

1. 对象元数据在 storage 数据库。
2. 文件内容按 SHA-256 hash 存储并去重。
3. multipart complete 写 manifest，不合并成单个大文件。
4. range read 可流式读取单文件或 manifest 分片。
5. GC 清理过期 multipart、孤儿 part、孤儿 manifest、无引用 object part。
6. Controller 拦截危险 raw encoded key，Service 校验 decoded path segment。

## 使用边界

1. OSS 只做数据面和验签，不判断业务资源归属。
2. 业务模块应先校验用户和资源，再调用 credential 或 StorageService。
3. 前端直连 OSS 写入时必须持有业务模块签发的短期 Bearer writeToken。
4. 后端内部清理可直接调用 `StorageService`，但调用前仍应完成业务授权。
