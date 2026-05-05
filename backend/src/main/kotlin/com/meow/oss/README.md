# Meow OSS 模块说明（当前实现版，类 S3 API）

本文档以当前代码实现为准，描述 Meow OSS 模块的接口契约、鉴权方式与使用流程。

## 0. 设计与架构

### 0.1 设计目标

1. 接口风格接近 S3：`/file/{bucket}/{key}`，通过 query 参数驱动 multipart 生命周期。
2. 同时支持小文件直传和大文件分片上传。
3. 对象读取支持 `Range`，可直接用于音视频拖拽播放。
4. 读写访问分离：写入使用短期写令牌，私有读取使用短期签名。
5. 持久层记录对象元数据与分片任务，物理文件落本地磁盘。

### 0.2 请求主链路

`HTTP Request -> StorageController -> StorageService(LocalStorageServiceImpl) -> Mapper(MyBatis) -> DB + Local FS`

### 0.3 当前能力清单

1. 写令牌签发与校验。
2. 私有对象读签名签发与校验。
3. 小文件上传（multipart 或 raw bytes）。
4. 分片上传（initiate/upload part/complete）。
5. 对象下载（全量 + Range）。
6. 对象元数据查询（GET `?meta=1` + HEAD）。
7. 对象删除。
8. 分片 SHA-256 校验。
9. 按内容哈希去重存储（相同内容复用同一物理文件）。

## 1. 路径模型与 S3 对照

### 1.1 路径模型

- Bucket：`public` 或 `private`
- Key：`/file/{bucket}/**` 中 bucket 之后的全部路径
- 对象地址：`/file/{bucket}/{key}`

示例：

- `bucket = public`
- `key = video/demo.mp4`
- 对象路径：`/file/public/video/demo.mp4`

### 1.2 与 S3 概念对照

- `PUT /file/{bucket}/{key}`：类似 `PutObject`
- `GET /file/{bucket}/{key}`：类似 `GetObject`
- `HEAD /file/{bucket}/{key}`：类似 `HeadObject`
- `DELETE /file/{bucket}/{key}`：类似 `DeleteObject`
- `POST /file/{bucket}/{key}?uploads=1`：类似 `CreateMultipartUpload`
- `PUT /file/{bucket}/{key}?uploadId=...&partNumber=...`：类似 `UploadPart`
- `POST /file/{bucket}/{key}?uploadId=...&complete=1`：类似 `CompleteMultipartUpload`

## 2. 鉴权与访问控制

### 2.1 全局规则

1. 安全层放行 `GET/HEAD /file/**`，但控制器会继续做 bucket 级访问校验。
2. 所有写操作都需要 `X-Write-Token`。
3. 写令牌、读签名接口本身需要登录态（`Authorization: Bearer <accessToken>`）。
4. 所有写对象接口（PUT/POST/DELETE `/file/**`）也需要登录态（Bearer）+ 写令牌。

### 2.2 Bucket 访问规则

1. `public`：可直接读（GET/HEAD），无需签名。
2. `private`：读请求必须带 `expires` + `sign`，否则返回 `401`。

### 2.3 写令牌机制

1. 先调用 `POST /file/{bucket}/{key}?tokenWrite=1` 申请写令牌。
2. 写请求在 header 中携带 `X-Write-Token: <token>`。
3. 写令牌为 RS256 JWT，包含 `bucket`、`key`、`action=oss:PutObject`、`exp` 等字段，并通过 `kid` 指向 JWKS 公钥。
4. OSS 使用 JWKS 公钥验签，校验 `exp` 与 `bucket/key` 权限范围。

JWKS 拉取与校验流程：

1. OSS 从 `meow.storage.auth.jwks-url` 拉取 JWKS，按 `kid` 选择公钥。
2. 验签失败时会触发一次强制刷新 JWKS，再次尝试验签。
3. JWKS 会按 `meow.storage.auth.jwks-cache-seconds` 缓存，避免频繁拉取。

### 2.4 私有读签名机制

1. 先调用 `POST /file/{bucket}/{key}?signRead=1` 获取 `sign` 和 `expires`。
2. 访问私有对象时拼接 `?expires=...&sign=...`。

## 3. API 总览（当前实现）

| 分类         | Method | Path                                               | 认证要求                    | 说明                          |
| ------------ | ------ | -------------------------------------------------- | --------------------------- | ----------------------------- |
| 申请写令牌 | POST   | `/file/{bucket}/{key}?tokenWrite=1`               | Bearer                      | 按 bucket/key 申请写令牌       |
| 申请读签名 | POST   | `/file/{bucket}/{key}?signRead=1`                 | Bearer                      | 按 bucket/key 申请读签名       |
| 小文件上传   | PUT    | `/file/{bucket}/{key}`                             | Bearer + `X-Write-Token`    | 支持 multipart 或 raw bytes   |
| 初始化分片   | POST   | `/file/{bucket}/{key}?uploads=1`                   | Bearer + `X-Write-Token`    | 返回 `uploadId`               |
| 上传分片     | PUT    | `/file/{bucket}/{key}?uploadId=...&partNumber=...` | Bearer + `X-Write-Token`    | 上传单个分片                  |
| 完成分片     | POST   | `/file/{bucket}/{key}?uploadId=...&complete=1`     | Bearer + `X-Write-Token`    | 合并并校验分片                |
| 下载对象     | GET    | `/file/{bucket}/{key}`                             | public 免签；private 需签名 | 支持 `Range`                  |
| 查询元数据   | GET    | `/file/{bucket}/{key}?meta=1`                      | 同下载规则                  | 返回 JSON 元数据              |
| 查询元信息头 | HEAD   | `/file/{bucket}/{key}`                             | 同下载规则                  | 返回 header                   |
| 删除对象     | DELETE | `/file/{bucket}/{key}`                             | Bearer + `X-Write-Token`    | 删除对象映射与文件            |

## 4. 接口契约

### 4.1 通用响应

JSON 接口统一返回 `ApiResponse<T>`：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

说明：

1. `code = 0` 表示业务成功。
2. `code != 0` 表示业务失败（配合 HTTP 状态码判断）。

### 4.2 申请写令牌

`POST /file/{bucket}/{key}?tokenWrite=1&expireSeconds=300`


响应 `data`：

```json
{
  "token": "<jwt_header>.<jwt_payload>.<jwt_signature>",
  "expires": 1760000000
}
```

说明：`token` 为 RS256 JWT，包含 `bucket`、`key`、`action=oss:PutObject`、`exp`，并带 `kid` 以匹配 JWKS 公钥。

示例（解码后的 Header/Payload）：

```json
// Header
{
  "alg": "RS256",
  "typ": "JWT",
  "kid": "meow-oss-key-1"
}
```

```json
// Payload
{
  "iss": "meow-oss",
  "sub": "oss-write-token",
  "action": "oss:PutObject",
  "bucket": "public",
  "key": "docs/demo.txt",
  "exp": 1760000000,
  "iat": 1759999100
}
```

说明：实际返回的 `token` 为 Base64URL 编码后的三段式字符串 `header.payload.signature`。


### 4.3 申请私有读签名

`POST /file/{bucket}/{key}?signRead=1&expireSeconds=300`

响应 `data`：

```json
{
  "sign": "<signature>",
  "expires": 1760000000,
  "url": "http://localhost:8080/file/private/video/secret.mp4?expires=...&sign=..."
}
```

### 4.4 上传对象（PutObject）

`PUT /file/{bucket}/{key}`

请求头：

1. `X-Write-Token: <token>`

请求体支持两种方式：

1. `multipart/form-data`，字段名 `file`
2. raw bytes（直接二进制请求体）

成功响应 `data`：

```json
{
  "key": "docs/readme.txt",
  "url": "http://localhost:8080/file/public/docs/readme.txt"
}
```

### 4.5 初始化分片上传（CreateMultipartUpload）

`POST /file/{bucket}/{key}?uploads=1`

可选参数：

1. `contentType`（query）

请求头：

1. `X-Write-Token: <token>`

成功响应 `data`：

```json
{
  "uploadId": "<uuid>",
  "bucket": "public",
  "key": "video/demo.mp4"
}
```

### 4.6 上传分片（UploadPart）

`PUT /file/{bucket}/{key}?uploadId=<uploadId>&partNumber=<n>`

请求头：

1. `X-Write-Token: <token>`

请求体：

1. 推荐 `multipart/form-data` 的 `file`
2. 也支持 raw bytes

约束：

1. `partNumber > 0`

### 4.7 完成分片（CompleteMultipartUpload）

`POST /file/{bucket}/{key}?uploadId=<uploadId>&complete=1`

请求头：

1. `X-Write-Token: <token>`

行为：

1. 按分片名顺序合并。
2. 每个分片会校验对应 `.sha256`。
3. 校验失败返回 `STORAGE_MULTIPART_INCOMPLETE`。

成功响应 `data`：

```json
{
  "key": "video/demo.mp4",
  "url": "http://localhost:8080/file/public/video/demo.mp4"
}
```

### 4.8 下载对象（GetObject）

`GET /file/{bucket}/{key}`

行为：

1. 无 `Range` 时返回 `200` 全量内容。
2. 有 `Range` 时返回 `206` 分段内容。
3. 始终返回 `Accept-Ranges: bytes`。

私有对象需追加：

1. `expires`
2. `sign`

### 4.9 元数据查询

1. `GET /file/{bucket}/{key}?meta=1`：返回 JSON 元数据。
2. `HEAD /file/{bucket}/{key}`：返回对象头信息。

`HEAD` 额外响应头：

1. `X-Object-Key`
2. `X-Object-Bucket`
3. `X-Object-Hash`
4. `X-Object-Created-At`

### 4.10 删除对象（DeleteObject）

`DELETE /file/{bucket}/{key}`

请求头：

1. `X-Write-Token: <token>`

说明：

1. 删除 bucket+key 元数据映射。
2. 若该物理文件仍被其他 key 引用，不会删除物理文件。

## 5. 错误码与 HTTP 映射

| code | name                         | HTTP | 含义                   |
| ---- | ---------------------------- | ---- | ---------------------- |
| 2001 | STORAGE_OBJECT_NOT_FOUND     | 404  | 对象不存在             |
| 2002 | STORAGE_UPLOAD_INIT_FAILED   | 500  | 初始化分片任务失败     |
| 2003 | STORAGE_UPLOAD_NOT_FOUND     | 404  | 上传任务不存在或已过期 |
| 2004 | STORAGE_PART_INVALID         | 400  | 分片编号非法           |
| 2005 | STORAGE_MULTIPART_INCOMPLETE | 400  | 分片缺失或校验失败     |
| 2500 | STORAGE_IO_ERROR             | 500  | 本地存储读写异常       |
| 1007 | TOKEN_INVALID                | 401  | 写令牌或读签名无效     |
| 1008 | TOKEN_EXPIRED                | 401  | 写令牌或读签名过期     |

## 6. 配置项

`application.yaml` 相关配置：

```yaml
meow:
  storage:
    datasource:
      url: jdbc:postgresql://localhost:5432/meow_storage
      username: postgres
      password: ""
    local:
      base-path: ./data/storage
      temp-path: ./data/temp
      token-secret: ReplaceThisWithAtLeast32CharsStorageTokenSecret
      write-token-expire-seconds: 900
      read-sign-expire-seconds: 300
    auth:
      issuer: meow-oss
      key-id: meow-oss-key-1
      jwks-url: http://auth.example.com/.well-known/jwks.json
      private-key-pem: ${MEOW_OSS_WRITE_TOKEN_PRIVATE_KEY_PEM}
      jwks-cache-seconds: 300
      clock-skew-seconds: 5
```

## 7. 快速自测（curl）

以下示例以 `bucket=public`、`key=docs/demo.txt` 为例。

### 7.1 先登录拿业务 accessToken

```bash
curl -X POST "http://localhost:8080/api/auth/login" \
   -H "Content-Type: application/json" \
   -d '{"account":"demo_user","password":"123456"}'
```

### 7.2 申请写令牌

```bash
curl -X POST "http://localhost:8080/file/public/docs/demo.txt?tokenWrite=1&expireSeconds=900" \
   -H "Authorization: Bearer <accessToken>"
```

### 7.3 上传对象

```bash
curl -X PUT "http://localhost:8080/file/public/docs/demo.txt" \
  -H "Authorization: Bearer <accessToken>" \
   -H "X-Write-Token: <writeToken>" \
   -F "file=@./demo.txt"
```

### 7.4 发起分片

```bash
curl -X POST "http://localhost:8080/file/public/video/demo.mp4?uploads=1&contentType=video/mp4" \
  -H "Authorization: Bearer <accessToken>" \
   -H "X-Write-Token: <writeTokenForVideoKey>"
```

### 7.5 上传分片

```bash
curl -X PUT "http://localhost:8080/file/public/video/demo.mp4?uploadId=<uploadId>&partNumber=1" \
  -H "Authorization: Bearer <accessToken>" \
   -H "X-Write-Token: <writeTokenForVideoKey>" \
   -F "file=@./part-1.bin"
```

### 7.6 完成分片

```bash
curl -X POST "http://localhost:8080/file/public/video/demo.mp4?uploadId=<uploadId>&complete=1" \
  -H "Authorization: Bearer <accessToken>" \
   -H "X-Write-Token: <writeTokenForVideoKey>"
```

### 7.7 Range 下载

```bash
curl -H "Range: bytes=0-1023" "http://localhost:8080/file/public/video/demo.mp4"
```

### 7.8 私有对象读签名

```bash
curl -X POST "http://localhost:8080/api/storage/sign/read" \
   -H "Authorization: Bearer <accessToken>" \
   -H "Content-Type: application/json" \
   -d '{"bucket":"private","key":"video/secret.mp4","expireSeconds":300}'
```

## 8. 实现文件索引

1. `backend/src/main/kotlin/com/meow/oss/controller/StorageController.kt`
2. `backend/src/main/kotlin/com/meow/oss/service/StorageService.kt`
3. `backend/src/main/kotlin/com/meow/oss/service/impl/LocalStorageServiceImpl.kt`
4. `backend/src/main/kotlin/com/meow/oss/config/StorageProperties.kt`
5. `backend/src/main/kotlin/com/meow/oss/config/StorageDataSourceConfig.kt`
6. `backend/src/main/kotlin/com/meow/oss/mapper/ObjectMetaDataMapper.kt`
7. `backend/src/main/kotlin/com/meow/oss/mapper/MultipartUploadMapper.kt`
8. `backend/src/main/resources/sql/schema-storage.sql`

## 9. 维护约定

1. 接口行为变更后，必须同步更新本 README。
2. 新增错误码后，必须同步更新 `ErrorCode` 与 `GlobalExceptionHandler` 映射。
3. 任何绕过分片校验或写令牌校验的改动，必须附带安全评审说明。

## 10. 未实现功能
1. 限制最小分片大小：

- 强制规定最小分片阈值（Minimum Part Size）：
  S3 强制规定，除了最后一个分片外，所有的分片大小不得小于 5MB。如果前端传了一个 2MB 的中间分片，后端直接返回 HTTP 400 Bad Request 拒绝接收。(本项目规定为100MB)

- 规定最大分片数量（Maximum Part Count）：
  例如，S3 规定一个文件的最大分片数量不能超过 10,000 个。这防止了恶意用户用极小的分片塞满后端的临时目录。

- 强校验总大小与最终 Hash：
  在 Complete 阶段，后端不仅要看文件能不能拼凑起来，还要核对“拼凑后的总字节数”是否等于 Init 阶段声明的总大小，并且重新计算合并后文件的 Hash，如果不一致，直接丢弃并报错。(前端需要提供总大小参数和sha256参数)

2. oss文件系统上要分片存储，分片大小规定为100MB，与前端一致。
- 分片也采用哈希分桶命名，即不准出现part1、part2的命名，而是每个分片都按照内容哈希命名，且在数据库记录分片编号与哈希的映射关系。这样可以避免分片被恶意覆盖或重复上传导致的安全问题。
3. oss鉴权方面，除了现有的写令牌和读签名机制，还可以考虑增加以下功能：
- 非对称加密鉴权：引入公私钥对，写令牌由后端使用私钥签发，前端使用公钥验证。这样即使写令牌被泄露，也无法伪造新的令牌。
