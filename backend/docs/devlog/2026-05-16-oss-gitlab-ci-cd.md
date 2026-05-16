# 2026-05-16 - OSS GitLab CI/CD 迁移

## 目标

1. 将后端 CI/CD 从 GitHub Actions 迁移到 GitLab CI。
2. MR/PR 或 main 分支后端变更时自动跑后端测试与打包。
3. OSS e2e 出现在流水线中，但需要人工批准/点击后运行。
4. stress/perf 不进入当前流水线。

## 主要改动

1. 新增 GitLab 子流水线定义（.gitlab/backend.yml）。
2. 在根流水线中根据后端相关变更触发子流水线，个人分支普通 push 不触发。
3. 后端流水线默认跑 test + package，e2e 作为手动 job。
4. stress/perf 从流水线中移除。
5. e2e 运行时由脚本生成 credential encrypted key / JWKS，不引入真实密钥。

## 测试覆盖

1. 后端单测（./mvnw test）。
2. OSS e2e（run-all.py --skip-stress）。
3. OSS e2e（run-all.py --skip-stress，手动触发）。

## 验证结果

1. 未在本地执行，待 GitLab CI 验证。

## 结论

GitLab CI 已收窄为 MR/main 触发的 test + package，e2e 保留为手动入口。
