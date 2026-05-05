# Devlog - 2026-05-05 - OSS 写令牌切换为 RS256 + JWKS

## 目标

- 将 OSS 写令牌升级为 RS256 JWT。
- 支持 JWKS 拉取与缓存，便于密钥轮换。

## 主要改动

### 1. 写令牌签发与验签

- 写令牌改为 RS256 JWT，包含 `bucket`、`key`、`action=oss:PutObject`、`exp`。
- 通过 `kid` 匹配 JWKS 公钥进行验签，失败时触发刷新重试。

### 2. 配置补齐

- 新增 `meow.storage.auth` 配置项，提供 issuer、kid、JWKS URL、私钥与缓存时间。
- 测试环境使用 classpath JWKS 与测试私钥。

### 3. 测试补充

- 新增写令牌 JWT 载荷断言测试（bucket/key/action/exp）。

## 验证结果

- StorageSecurityIntegrationTest 通过。

## 结论

- OSS 写令牌具备非对称签名与 JWKS 验签能力，为后续密钥轮换铺路。
