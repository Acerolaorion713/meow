# Devlog - 2026-05-13 - OSS e2e 持久化、完整性与负向场景增强

## 目标

1. 补齐 OSS Python e2e 对持久化、文件系统一致性、文件名编码、数据完整性和负向场景的覆盖。
2. 保持 e2e/stress 使用真实 Spring Boot、真实 PostgreSQL 和真实文件系统。
3. 不削弱现有断言，不绕过鉴权，不让失败路径返回 0。

## 主要改动

1. `run-all.py` 新增 `--include-integrity`、`--include-persistence`、`--persistence-only`、`--pg-stop-command`、`--pg-start-command`。
2. 新增 `oss_integrity.py`，交叉检查 `object_meta`、`object_part`、manifest JSON、part 文件和普通 hash 文件，输出 `integrity-report-{stage}`。
3. 新增 `oss_persistence.py`，执行 seed -> app restart -> verify，并支持显式 PostgreSQL 服务重启后的 verify。
4. `oss_e2e.py` 新增文件名编码、元数据/HEAD header、鉴权/token 负向、非法 Range、multipart 负向和删除物理清理场景。
5. `oss_stress.py` 为各 workload 增加 lightweight correctness validation，并把 validation failure 计入 `unexpectedFailed`。
6. 修复 `HEAD /file/{bucket}/{key}` 未返回 `Accept-Ranges: bytes` 的契约缺口，使 HEAD 与 GET 的 Range 能力声明一致。

## 测试覆盖

1. 文件名：空格、中文、`+`、括号、`#`、`%` 均通过真实 URL quote 后 PUT/GET/meta。
2. 持久化：public、private、multipart 和特殊 key 对象在 Spring Boot 重启后保持 DB/FS 指纹一致并可读。
3. 完整性：hash、size、路径逃逸、manifest、parts、普通对象 orphan、manifest orphan、part orphan。
4. 负向：缺鉴权、缺 write token、过期 write token、错 scope write token、过期 private sign、错误 secret sign、非法 Range、multipart complete 失败路径。
5. Stress correctness：same-key final content、DB 行数、ordinary orphan、multipart digest/range、range sampled slices、private read expected reject 和 GC residue。

## 验证结果

本次已执行两轮真实 e2e/stress 验证：

1. `.\.venv\Scripts\python.exe scripts\e2e\run-all.py --pg-user postgres --pg-password 你的数据库密码 --skip-stress --include-integrity --include-persistence --keep-env`
   - 结果：PASS
   - 功能 e2e：14/14 PASS
   - `integrity-report-after-functional`: `passed=True`
   - `persistence-report-seed`: `passed=True`
   - `persistence-report-after-app-restart`: `passed=True`
2. `.\.venv\Scripts\python.exe scripts\e2e\run-all.py --pg-user postgres --pg-password 你的数据库密码 --include-integrity --include-persistence --keep-env`
   - 结果：PASS
   - 功能 e2e：14/14 PASS
   - `integrity-report-after-functional`: `passed=True`
   - `integrity-report-after-stress`: `passed=True`
   - `persistence-report-seed`: `passed=True`
   - `persistence-report-after-app-restart`: `passed=True`
   - `stress-report`: `unexpectedFailed=0`，`validationFailures=0`

报告文件：

1. `target/e2e-reports/e2e-report.txt`
2. `target/e2e-reports/integrity-report-*.txt`
3. `target/e2e-reports/persistence-report-*.txt`
4. `target/e2e-reports/stress-report.txt`

## 结论

OSS e2e 体系从“功能 + 并发压力”扩展为“功能 + 持久化 + DB/FS 完整性 + 负向安全场景 + stress correctness validation”的验收链路。后续 OSS 写入、删除、GC、manifest 或鉴权改动，需要继续保持这些真实链路通过。
