# 后端模块速查

本文档供 LLM 辅助改后端代码时使用，只暴露模块用法、入口和边界，不展开实现细节。

## 通用规则

1. JSON API 统一返回 `ApiResponse<T>`。
2. 业务错误使用 `BusinessException(ErrorCode, message?)`。
3. 不绕过 `SecurityConfig`、`JwtAuthenticationFilter` 或 Controller 鉴权。
4. 用户 JWT 和资源凭据 token 分开处理。
5. 不新增任意 `bucket/key` 的通用 HTTP 签发入口。

## auth

包路径：`com.meow.auth`

用途：用户注册、登录、刷新 token、登出、查询当前用户。

HTTP API：

```text
POST /api/auth/register
POST /api/auth/login
POST /api/auth/refresh
POST /api/auth/logout
GET  /api/users/me
```

内部 Service：

```kotlin
AuthService.register(request)
AuthService.login(request)
AuthService.refreshToken(request)
AuthService.logout(request)

UserService.findById(userId)
UserService.findByUsername(username)
UserService.findByEmail(email)
UserService.findByAccount(account)
UserService.getCurrentUserInfo()
```

需要当前登录用户时使用 `SecurityUtil`。不要把 credential 资源 token 当作用户 JWT。

## security

包路径：`com.meow.security`

用途：请求认证、用户 JWT 校验、401/403 处理。

主要组件：

```text
SecurityConfig
JwtAuthenticationFilter
JwtTokenProvider
JwtProperties
LoginUser
AuthenticationEntryPointImpl
AccessDeniedHandlerImpl
```

行为：

1. 用户登录 JWT 是 HS256 auth token。
2. 未登录或 token 无效返回 401。
3. 已登录但无权限返回 403。

不要把用户 JWT 迁移到 credential 模块。

## credential

包路径：`com.meow.credential`

用途：后端内部签发资源凭据。它不是登录系统，也没有 HTTP API。

内部 Service：

```kotlin
CredentialService.issueResourceCredential(request: IssueResourceCredentialRequest): SignedCredentialResponse
```

请求字段示例：

```kotlin
IssueResourceCredentialRequest(
    action = "oss:PutObject",
    bucket = "public",
    key = "path/to/object.bin",
    subject = "user:123",
    purpose = "upload_source_video",
    audience = "meow-oss",
    expireSeconds = 300,
)
```

允许值：

```text
action:   oss:PutObject, oss:DeleteObject
audience: meow-oss
purpose:  upload_source_video, upload_cover, media_output_write, e2e_oss_put, e2e_oss_delete
```

Token 形态：

```text
RS256 JWT，包含 kid、iss、sub、aud、jti、action、bucket、key、purpose、iat、exp
```

边界：

1. 业务模块必须先校验用户身份、资源归属、purpose、bucket、key，再调用 credential。
2. credential 只负责签名，不负责业务授权。
3. 不要通过 HTTP 暴露 `CredentialService`。
4. 不要新增或恢复 `/file/**?tokenWrite`、`/file/**?signRead`。

密钥格式：

```text
支持：   PKCS#8 BEGIN PRIVATE KEY / BEGIN ENCRYPTED PRIVATE KEY
不支持： PKCS#1 BEGIN RSA PRIVATE KEY
```

## oss

包路径：`com.meow.oss`

用途：对象存储数据面，负责对象读写、删除、分片上传、GC，以及 token/sign 验证。

HTTP API：

```text
PUT    /file/{bucket}/{key}
GET    /file/{bucket}/{key}
HEAD   /file/{bucket}/{key}
GET    /file/{bucket}/{key}?meta
DELETE /file/{bucket}/{key}

POST   /file/{bucket}/{key}?uploads
PUT    /file/{bucket}/{key}?uploadId={id}&partNumber={n}
POST   /file/{bucket}/{key}?uploadId={id}&complete
GET    /file/{bucket}/{key}?uploadId={id}&parts
```

内部数据 Service：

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

写权限：

```text
Header: X-Write-Token
PUT / 分片上传期望 action: oss:PutObject
DELETE 期望 action:        oss:DeleteObject
验签组件:                  OssWriteTokenVerifier
```

读权限：

```text
public bucket:  不需要读签名
private bucket: 需要 expires + sign 查询参数
签名/验签组件:   PrivateReadUrlSigner
```

边界：

1. OSS 只验证 write token 和 private read sign。
2. OSS 不签发 credential token。
3. OSS 不暴露通用 token/sign 创建接口。
4. `PrivateReadUrlSigner` 是 OSS 内部 HMAC signer，不属于 credential。

## common

包路径：`com.meow.common`

用途：公共响应、异常、错误码和小工具。

主要组件：

```text
ApiResponse
BusinessException
ErrorCode
GlobalExceptionHandler
PasswordUtil
SecurityUtil
TokenHashUtil
UUIDTypeHandler
```

规则：

1. 新业务错误优先加到 `ErrorCode`，不要散落硬编码数字。
2. 已知框架异常由 `GlobalExceptionHandler` 统一转换。
3. 工具函数保持小而轻，不引入业务依赖。

## config

包路径：`com.meow.config`

用途：全局 Spring 配置。

主要组件：

```text
SecurityConfig
OpenApiConfig
```

规则：

1. 接口访问规则集中放在 `SecurityConfig`。
2. 不在 config 类里写模块业务逻辑。

## 常见改法

新增需要登录的业务接口：

```text
业务模块 Controller
  -> 通过 security/auth 工具读取当前用户
  -> 校验业务资源
  -> 调用内部 Service
  -> 返回 ApiResponse
```

未来业务模块签发 OSS 上传 token：

```text
校验 user/resource/purpose/key
调用 CredentialService.issueResourceCredential(action=oss:PutObject, audience=meow-oss, ...)
把 token 返回给调用方
```

删除 OSS 对象：

```text
前端/数据面 DELETE 需要 X-Write-Token，且 action=oss:DeleteObject
后端内部清理应先完成业务授权，再调用 StorageService
```

未来业务模块生成 private read URL：

```text
校验 user/resource/key
调用 PrivateReadUrlSigner.createSignature(bucket, key, expireSeconds)
拼出 /file/{bucket}/{key}?expires=...&sign=...
```
