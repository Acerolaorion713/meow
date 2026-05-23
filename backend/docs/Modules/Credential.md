# Credential 模块

代码位置：`src/main/kotlin/com/meow/credential`

用途：后端内部签发短期资源凭据。它不是登录系统，不签发用户 JWT，也不暴露 HTTP API。

## 内部 Service

```kotlin
CredentialService.issueResourceCredential(
    IssueResourceCredentialRequest(
        action = "oss:PutObject",
        bucket = "public",
        key = "video/source.mp4",
        subject = "user:123",
        purpose = "upload_source_video",
        audience = "meow-oss",
        expireSeconds = 300,
    )
): SignedCredentialResponse
```

响应：

```kotlin
SignedCredentialResponse(
    token = "...",
    expiresAtEpochSecond = 1760000000,
    kid = "credential-key-1",
)
```

## 允许值

当前签发侧有 allowlist：

| 字段 | 允许值 |
| --- | --- |
| `action` | `oss:PutObject`, `oss:DeleteObject` |
| `audience` | `meow-oss` |
| `purpose` | `upload_source_video`, `upload_subtitle`, `upload_avatar`, `upload_cover`, `upload_tutorial_source`, `media_output_write`, `e2e_oss_put`, `e2e_oss_delete` |

`subject` 应表达真实主体，例如：

```text
user:{id}
service:{name}
media-task:{id}
```

不要在生产签发中使用固定占位 subject。

## Token 内容

Credential 签发 RS256 JWT：

```json
{
  "iss": "meow-credential",
  "sub": "user:123",
  "jti": "uuid",
  "aud": "meow-oss",
  "action": "oss:PutObject",
  "bucket": "public",
  "key": "video/source.mp4",
  "purpose": "upload_source_video",
  "iat": 1760000000,
  "exp": 1760000300
}
```

Header 包含：

```json
{
  "alg": "RS256",
  "kid": "credential-key-1"
}
```

## 配置

配置前缀：`meow.credential`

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

`private-key-pem` 支持：

1. 直接 PEM 文本。
2. `file:/path/to/private.pem`。
3. 普通本地文件路径。

支持的私钥格式：

```text
-----BEGIN PRIVATE KEY-----
-----BEGIN ENCRYPTED PRIVATE KEY-----
```

不支持传统 PKCS#1：

```text
-----BEGIN RSA PRIVATE KEY-----
```

如使用 OpenSSL 传统 RSA 私钥，需要先转换为 PKCS#8。

## 正确调用链

```text
业务模块
  -> 校验用户身份
  -> 校验资源归属
  -> 校验用途 purpose
  -> 生成受控 bucket/key
  -> 调用 CredentialService.issueResourceCredential(...)
  -> 返回短期资源凭据

OSS 数据面
  -> 接收 X-Write-Token
  -> 通过 JWKS 公钥验签
  -> 校验 issuer/audience/expiration/action/bucket/key
  -> 执行对象操作
```

## 禁止事项

1. 不要为 credential 新增 HTTP Controller。
2. 不要通过 OSS 暴露任意 `bucket/key` 签发入口。
3. 不要恢复 `/file/**?tokenWrite`。
4. 不要恢复 `/file/**?signRead`。
5. 不要把用户登录 JWT 迁移到 credential。
6. 不要在 credential 中判断业务资源归属。
