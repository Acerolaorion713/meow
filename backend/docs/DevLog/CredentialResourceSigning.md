# Credential 资源凭据迁移

日期：2026-05-15

## 背景

本次迁移把 OSS 写凭据从 OSS 内部私钥签发改为独立的 `credential` 内部模块签发。目标是让资源凭据成为后端内部能力，避免外部用户通过 OSS HTTP 入口为任意 `bucket/key` 获取 token 或 private read sign。

## 当前结果

1. `credential` 是内部 Spring Service，不暴露 HTTP API。
2. OSS 不依赖 `CredentialService` 签发 write token。
3. OSS Controller 只验证 token/sign，然后执行对象操作。
4. `/file/**?tokenWrite` 已删除。
5. `/file/**?signRead` 已删除。
6. private read sign 由 OSS 内部 `PrivateReadUrlSigner` 验证，不属于 credential。
7. e2e 脚本本地生成 write/delete token 和 private read sign。

## Credential 签发

内部入口：

```kotlin
CredentialService.issueResourceCredential(request)
```

签发结果是 RS256 JWT，包含：

```text
iss
sub
jti
aud
action
bucket
key
purpose
iat
exp
```

当前 allowlist：

```text
action:   oss:PutObject, oss:DeleteObject
audience: meow-oss
purpose:  upload_source_video, upload_cover, media_output_write, e2e_oss_put, e2e_oss_delete
```

私钥只支持 PKCS#8：

```text
BEGIN PRIVATE KEY
BEGIN ENCRYPTED PRIVATE KEY
```

不支持传统 PKCS#1：

```text
BEGIN RSA PRIVATE KEY
```

## OSS 验签

`OssWriteTokenVerifier` 使用 JWKS 公钥验签，并校验：

```text
issuer
audience
signature
expiration
action
bucket
key
```

action 语义：

```text
PUT /file/**                      -> oss:PutObject
POST /file/**?uploads=1           -> oss:PutObject
PUT /file/**?uploadId&partNumber  -> oss:PutObject
POST /file/**?uploadId&complete   -> oss:PutObject
GET /file/**?uploadId&parts       -> oss:PutObject
DELETE /file/**                   -> oss:DeleteObject
```

## JWKS

JWKS 拉取支持：

1. 本地文件路径。
2. `file:` URL。
3. HTTP/HTTPS URL。

HTTP/HTTPS URL 已配置连接超时和读取超时。`jwks-cache-seconds` 会限制在 `5..86400` 秒。

## 后续原则

1. API 主服务或业务模块负责判断用户、资源归属、用途和路径。
2. 业务模块确认合法后才能调用 `CredentialService`。
3. OSS 不应该重新承担签发职责。
4. 不要恢复通用 token/sign HTTP 签发入口。
