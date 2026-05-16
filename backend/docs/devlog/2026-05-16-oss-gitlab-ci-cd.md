# 2026-05-16 - OSS GitLab CI/CD 迁移

## 目标

1. 将后端 CI/CD 从 GitHub Actions 迁移到 GitLab CI。
2. PR 到 main 自动跑后端测试与 OSS e2e。
3. push main 或手动触发时打包后端 jar 并上传 artifact。
4. OSS stress 独立调度，不作为 PR 必跑。

## 主要改动

1. 新增 GitLab 子流水线定义（.gitlab/backend.yml）。
2. 在根流水线中触发后端子流水线，并按触发源注入开关变量。
3. schedule 触发 stress-only 流水线，跳过 test/e2e/package。
4. package 仅在 main 分支 push 或 web pipeline 时执行。
5. e2e 运行时由脚本生成 credential encrypted key / JWKS，不引入真实密钥。

## 测试覆盖

1. 后端单测（./mvnw test）。
2. OSS e2e（run-all.py --skip-stress）。
3. OSS stress（run-all.py --keep-env）。

## 验证结果

1. 未在本地执行，待 GitLab CI 验证。

## 结论

GitLab CI 已覆盖 MR 测试、主干打包与可选 stress，并明确 schedule stress-only 行为。
