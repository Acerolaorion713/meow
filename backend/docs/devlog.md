# OSS 开发日志

本目录用于记录 OSS 模块的研发日志，按日期归档，便于追踪功能演进、问题修复和验证结论。

## 索引

最新 credential 迁移日志：[2026-05-15 - Credential 资源凭据签发迁移](./devlog/2026-05-15-credential-resource-signing.md)

1. [2026-04-17 - OSS V1 基础落地](./devlog/2026-04-17-oss-v1-bootstrap.md)
2. [2026-04-24 - OSS 鲁棒性增强与测试补全](./devlog/2026-04-24-oss-hardening-and-test-expansion.md)
3. [2026-04-25 - OSS 测试分层与压测样例落地](./devlog/2026-04-25-oss-test-layering-and-bench-samples.md)
4. [2026-05-05 - OSS 大文件流式测试补全](./devlog/2026-05-05-oss-large-file-streaming-tests.md)
5. [2026-05-05 - OSS 写令牌切换为 RS256 + JWKS](./devlog/2026-05-05-oss-write-token-jwks.md)
6. [2026-05-10 - OSS 清单存储与流式拼接](./devlog/2026-05-10-oss-manifest-streaming.md)
7. [2026-05-11 - OSS 清单化收敛与文档对齐](./devlog/2026-05-11-oss-manifest-alignment.md)
8. [2026-05-12 - OSS 断点续传、GC、Python e2e 与并发写修复](./devlog/2026-05-12-oss-resume-gc.md)
9. [2026-05-13 - OSS e2e 持久化、完整性与负向场景增强](./devlog/2026-05-13-oss-e2e-integrity-persistence.md)
10. [2026-05-14 - OSS JWKS 轮换、删除锁、manifest 发布与安全回归](./devlog/2026-05-14-oss-jwks-delete-lock-manifest-security.md)
11. [2026-05-15 - Credential 资源凭据签发迁移](./devlog/2026-05-15-credential-resource-signing.md)
12. [2026-05-16 - OSS GitLab CI/CD 迁移](./devlog/2026-05-16-oss-gitlab-ci-cd.md)

## 维护约定

1. 文件命名：`YYYY-MM-DD-主题.md`
2. 推荐结构：目标、主要改动、测试覆盖、验证结果、结论。
3. 只记录事实性变更与结论，避免重复粘贴大段代码。
4. 如果同一天有多个相关改动，可以追加到当天日志中；若主题差异很大，再新建同日期不同主题文件。
