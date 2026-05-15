# 2026-05-15 - Credential 资源凭据签发迁移

## 摘要

OSS 写令牌的私钥签发职责已经从 OSS 模块迁移到新的内部 `credential` 模块。

Credential 的定位很窄：只签发已经由业务模块确认合法的资源访问范围。它不处理用户登录，不判断业务权限，不审查 bucket/key 业务策略，也不接管私有读 URL。

## 主要改动

1. 新增 `CredentialService.issueResourceCredential(...)` 作为内部签发接口。
2. 新增加密 PKCS#8 私钥加载和 passphrase 解密支持。
3. 删除旧的 OSS 签发/验签混合类 `OssWriteTokenJwtProvider`。
4. 新增 `OssWriteTokenVerifier`，OSS 只保留 JWKS 公钥验签职责。
5. `LocalStorageServiceImpl.createWriteToken(...)` 改为委托 `CredentialService` 签发。
6. OSS 继续检查 `action`、`bucket`、`key` 和过期时间。
7. 私有读签名继续使用 OSS HMAC 和 `MEOW_STORAGE_TOKEN_SECRET`，未迁移到 credential。
8. e2e key 生成改为加密 credential 私钥和对应 JWKS。
9. Python e2e/stress 的正常写令牌路径改为通过服务端 credential 签发。

## 配置变化

签发侧新增 `MEOW_CREDENTIAL_*`：

1. `MEOW_CREDENTIAL_ISSUER`
2. `MEOW_CREDENTIAL_KEY_ID`
3. `MEOW_CREDENTIAL_PRIVATE_KEY_PEM`
4. `MEOW_CREDENTIAL_PRIVATE_KEY_PASSPHRASE`
5. `MEOW_CREDENTIAL_DEFAULT_EXPIRE_SECONDS`
6. `MEOW_CREDENTIAL_MIN_EXPIRE_SECONDS`
7. `MEOW_CREDENTIAL_MAX_EXPIRE_SECONDS`
8. `MEOW_CREDENTIAL_CLOCK_SKEW_SECONDS`

OSS 验签侧保留：

1. `MEOW_OSS_WRITE_TOKEN_ISSUER`
2. `MEOW_OSS_WRITE_TOKEN_JWKS_URL`
3. `MEOW_OSS_WRITE_TOKEN_JWKS_CACHE_SECONDS`
4. `MEOW_OSS_WRITE_TOKEN_CLOCK_SKEW_SECONDS`

兼容期仍保留 `MEOW_OSS_WRITE_TOKEN_PRIVATE_KEY_PEM` 和 `MEOW_OSS_WRITE_TOKEN_KID` 作为回退，但新部署应使用 `MEOW_CREDENTIAL_PRIVATE_KEY_PEM` 和 `MEOW_CREDENTIAL_KEY_ID`。

## 验证结果

迁移后已验证：

1. `.\mvnw.cmd test "-Dtest=CredentialPrivateKeyProviderTest,CredentialServiceTest,OssWriteTokenVerifierTest,JwksKeyProviderTest"`：15 个测试通过。
2. `.\mvnw.cmd test`：65 个测试通过。
3. `.\mvnw.cmd test -Pstress-tests`：运行 10 个测试，0 失败，1 个既有条件跳过。
4. `python scripts/e2e/run-all.py --pg-user postgres --pg-password funare --skip-stress --keep-env`：功能 e2e 通过。
5. `python scripts/e2e/run-all.py --pg-user postgres --pg-password funare --keep-env`：功能 e2e 和 OSS stress workload `all` 通过，包括 `gc-with-residue-cleanup`。
