# Credential 设计说明

更贴近源码结构的说明见：[backend/src/main/kotlin/com/meow/credential/README.md](../src/main/kotlin/com/meow/credential/README.md)。

`credential` 是后端内部资源凭据签发模块，不是统一鉴权中心。

## 1. 职责

Credential 负责：

1. 加载 credential RSA 私钥。
2. 使用 `MEOW_CREDENTIAL_PRIVATE_KEY_PASSPHRASE` 解密加密 PKCS#8 私钥。
3. 管理签名 `kid`。
4. 在业务模块已经确认资源访问范围合法后，签发范围明确的资源访问 token。

第一版只暴露内部 Spring Service：

```kotlin
CredentialService.issueResourceCredential(request)
```

暂不暴露独立 credential HTTP API。

生产调用方必须先完成用户身份、业务权限、bucket/key/purpose 审查，再调用 credential。

## 2. 非职责

Credential 不负责：

1. 用户登录。
2. 替代 `auth` 或 `JwtTokenProvider`。
3. 判断业务权限。
4. 判断 bucket/key/purpose 是否符合业务规则。
5. 签发或验证私有读 URL。

用户登录仍然使用 `auth` + `JwtTokenProvider`，算法是 HS256，密钥来自 `jwt.secret`。

私有读 URL 仍然属于 OSS，继续使用 `MEOW_STORAGE_TOKEN_SECRET` 做 HMAC。

## 3. 调用链路

```text
API 主服务或当前兼容的 OSS tokenWrite 入口
  -> 校验用户身份、业务权限、bucket、key、purpose
  -> 调用 CredentialService.issueResourceCredential(...)
  -> 返回 RS256 JWT

OSS 写接口
  -> 接收 X-Write-Token
  -> 通过 JWKS 公钥验签
  -> 检查 issuer、audience、signature、expiration、action、bucket、key
```

OSS 只保留公钥验签材料：`meow.storage.auth.jwks-url`。

## 4. 签发侧配置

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

`private-key-pem` 可以是：

1. PEM 内容。
2. `file:/path/to/private.pem`。
3. 普通文件路径。

支持的私钥格式：

1. 未加密 PKCS#8：`-----BEGIN PRIVATE KEY-----`。
2. 加密 PKCS#8：`-----BEGIN ENCRYPTED PRIVATE KEY-----`。

如果私钥已加密，passphrase 必须正确。passphrase 错误时签发失败，不会静默降级。私钥为空时应用可以启动，但调用签发会明确失败。

## 5. OSS 验签侧配置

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

兼容期说明：

1. `MEOW_OSS_WRITE_TOKEN_PRIVATE_KEY_PEM` 仅作为 `MEOW_CREDENTIAL_PRIVATE_KEY_PEM` 的临时兼容回退。
2. `MEOW_OSS_WRITE_TOKEN_KID` 仅作为 `MEOW_CREDENTIAL_KEY_ID` 的临时兼容回退。
3. 新部署应使用 `MEOW_CREDENTIAL_*`。

`MEOW_STORAGE_TOKEN_SECRET` 不废弃，它仍然是 OSS 私有读 HMAC 密钥。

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
