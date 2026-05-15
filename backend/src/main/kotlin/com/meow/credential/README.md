# Credential 模块说明

`credential` 是后端内部的“资源凭据签发”模块。它不是统一鉴权中心，也不接管用户登录。

## 1. 模块定位

Credential 只负责一件事：在业务模块已经确认资源访问范围合法之后，使用受保护的 RSA 私钥签发一个范围明确的资源访问令牌。

它负责：

1. 加载 credential RSA 私钥。
2. 支持未加密 PKCS#8 私钥。
3. 支持加密 PKCS#8 私钥，并使用 passphrase 解密。
4. 管理签名用的 `kid`。
5. 签发包含 `action`、`bucket`、`key`、`purpose`、`aud`、`sub`、`iat`、`exp` 的 RS256 JWT。

它不负责：

1. 用户注册、登录、刷新 token、退出登录。
2. 替代 `auth` 模块或 `JwtTokenProvider`。
3. 判断用户是否有业务权限。
4. 判断 bucket/key/purpose 是否符合某个业务流程。
5. 私有读 URL 的签名或验签。

用户登录仍然使用 `auth` + `JwtTokenProvider`，算法仍然是 HS256，密钥仍然来自 `jwt.secret`。

私有读 URL 仍然属于 OSS 模块，继续用 `MEOW_STORAGE_TOKEN_SECRET` 做 HMAC 签名。

## 2. 目录结构

```text
com.meow.credential
  config/
    CredentialProperties.kt
  dto/
    IssueResourceCredentialRequest.kt
    SignedCredentialResponse.kt
  key/
    CredentialPrivateKeyProvider.kt
    RsaKeyUtils.kt
  service/
    CredentialService.kt
    CredentialServiceImpl.kt
```

## 3. 内部服务接口

第一版只提供后端单体内部 Spring Service，不暴露独立 HTTP API。

```kotlin
interface CredentialService {
    fun issueResourceCredential(request: IssueResourceCredentialRequest): SignedCredentialResponse
}
```

请求 DTO：

```kotlin
data class IssueResourceCredentialRequest(
    val action: String,
    val bucket: String,
    val key: String,
    val subject: String,
    val purpose: String,
    val audience: String = "meow-oss",
    val expireSeconds: Long? = null,
)
```

返回 DTO：

```kotlin
data class SignedCredentialResponse(
    val token: String,
    val expiresAtEpochSecond: Long,
    val kid: String,
)
```

`CredentialService` 只做基础参数校验、TTL 限制和签名，不做业务权限判断。

## 4. 运行机制

典型调用链：

```text
API 主服务或当前兼容的 OSS tokenWrite 入口
  -> 完成用户身份、业务权限、bucket/key/purpose 审查
  -> 调用 CredentialService.issueResourceCredential(...)
  -> 获得 RS256 JWT

OSS 写接口
  -> 从 X-Write-Token 读取 token
  -> 通过 JWKS 公钥验签
  -> 检查 issuer、audience、signature、expiration、action、bucket、key 是否匹配
```

因此：

1. 私钥只在 credential 模块中加载。
2. OSS 只持有 JWKS 公钥配置。
3. OSS 不再持有写令牌私钥，也不再负责签发写令牌。
4. 私有读 URL 不经过 credential。

## 5. 配置

签发侧配置：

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
    clock-skew-seconds: ${MEOW_CREDENTIAL_CLOCK_SKEW_SECONDS:5}
```

`private-key-pem` 支持三种形式：

1. PEM 字符串内容。
2. `file:/path/to/private.pem`。
3. 普通本地文件路径。

支持的私钥格式：

1. 未加密 PKCS#8：`-----BEGIN PRIVATE KEY-----`。
2. 加密 PKCS#8：`-----BEGIN ENCRYPTED PRIVATE KEY-----`。

加密私钥必须配置正确解密口令。解密口令错误时签发会失败，不会静默降级。`private-key-pem` 为空时可以启动应用，但调用签发时会明确报错：`Credential private key is missing`。

## 6. Token 结构

Credential 凭据令牌使用 RS256。

Header 至少包含：

```json
{
  "alg": "RS256",
  "kid": "<meow.credential.key-id>"
}
```

Claims 至少包含：

```json
{
  "iss": "meow-credential",
  "sub": "user:123",
  "aud": "meow-oss",
  "action": "oss:PutObject",
  "bucket": "public",
  "key": "video/source.mp4",
  "purpose": "upload_source_video",
  "iat": 1760000000,
  "exp": 1760000900
}
```

第一版只支持精确 `bucket` + `key`，暂不支持 `keyPrefix`。

## 7. OSS 验签边界

OSS 验签侧配置仍在 `meow.storage.auth`：

```yaml
meow:
  storage:
    auth:
      issuer: ${MEOW_OSS_WRITE_TOKEN_ISSUER:meow-credential}
      audience: ${MEOW_OSS_WRITE_TOKEN_AUDIENCE:meow-oss}
      jwks-url: ${MEOW_OSS_WRITE_TOKEN_JWKS_URL:}
      jwks-cache-seconds: ${MEOW_OSS_WRITE_TOKEN_JWKS_CACHE_SECONDS:300}
      clock-skew-seconds: ${MEOW_OSS_WRITE_TOKEN_CLOCK_SKEW_SECONDS:5}
```

兼容期配置：

1. `MEOW_OSS_WRITE_TOKEN_PRIVATE_KEY_PEM` 暂时作为 `MEOW_CREDENTIAL_PRIVATE_KEY_PEM` 的兼容回退。
2. `MEOW_OSS_WRITE_TOKEN_KID` 暂时作为 `MEOW_CREDENTIAL_KEY_ID` 的兼容回退。
3. 新部署应使用 `MEOW_CREDENTIAL_*`。

`MEOW_STORAGE_TOKEN_SECRET` 不废弃，仍然是 OSS 私有读 URL 的 HMAC 密钥。

## 8. 使用示例

未来 API 主服务可以在完成业务判断后这样调用：

```kotlin
credentialService.issueResourceCredential(
    IssueResourceCredentialRequest(
        action = "oss:PutObject",
        bucket = "public",
        key = "video/source.mp4",
        subject = "user:123",
        purpose = "upload_source_video",
        audience = "meow-oss",
        expireSeconds = 600,
    )
)
```

当前兼容路径中，`POST /file/{bucket}/{key}?tokenWrite=1` 仍然可用，但内部已经改为调用 credential 签发。
