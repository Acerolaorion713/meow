# 开发日志索引

本目录记录 OSS 与 credential 迁移相关的后端开发日志。文件名使用大驼峰，日期保留在索引中。

## 索引

1. 2026-04-17：[OSS V1 初始化](devlog/OssV1Bootstrap.md)
2. 2026-04-24：[OSS 加固与测试扩展](devlog/OssHardeningAndTestExpansion.md)
3. 2026-04-25：[OSS 测试分层与 benchmark 示例](devlog/OssTestLayeringAndBenchSamples.md)
4. 2026-05-05：[OSS 大文件流式测试](devlog/OssLargeFileStreamingTests.md)
5. 2026-05-05：[OSS write token JWKS](devlog/OssWriteTokenJwks.md)
6. 2026-05-10：[OSS manifest 流式读取](devlog/OssManifestStreaming.md)
7. 2026-05-11：[OSS manifest 对齐](devlog/OssManifestAlignment.md)
8. 2026-05-12：[OSS 断点续传与 GC](devlog/OssResumeGc.md)
9. 2026-05-13：[OSS e2e 完整性与持久化](devlog/OssE2EIntegrityPersistence.md)
10. 2026-05-14：[OSS JWKS、删除锁、manifest 安全](devlog/OssJwksDeleteLockManifestSecurity.md)
11. 2026-05-15：[Credential 资源凭据迁移](devlog/CredentialResourceSigning.md)
12. 2026-05-16：[OSS GitLab CI/CD](devlog/OssGitlabCiCd.md)

## 当前边界

1. `credential` 是内部 Spring Service，只负责资源凭据签发。
2. OSS 只负责数据面、write token 验签和 private read sign 验签。
3. 通用 HTTP 签发入口 `/file/**?tokenWrite` 与 `/file/**?signRead` 已删除。
4. `oss:PutObject` token 不能用于 `DELETE`，`oss:DeleteObject` token 不能用于上传。
