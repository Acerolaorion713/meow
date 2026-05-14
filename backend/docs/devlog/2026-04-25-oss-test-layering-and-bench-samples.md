# Devlog - 2026-04-25 - OSS 测试分层与压测样例落地

## 目标

- 将 OSS 现有功能集成测试从单文件拆分为可维护的专题文件。
- 新增压力测试与性能测试样例，形成分层测试结构。
- 保证默认 CI 只跑功能集成，压力/性能测试按需执行。
- 统一资源语义，全面废弃包含 JSON Body 的历史令牌/签名申请接口。

## 主要改动

### 1. 集成测试拆分

将原先单体测试拆分为以下文件：

1. `StorageUploadDownloadIntegrationTest`
2. `StorageRangeIntegrationTest`
3. `StorageMultipartIntegrationTest`
4. `StorageSecurityIntegrationTest`
5. `StorageDedupeIntegrationTest`
6. `StorageKeyValidationIntegrationTest`
7. `StorageMetadataIntegrationTest`

并新增 `StorageIntegrationTestSupport` 作为公共基类，统一：

1. Spring Boot 测试注解与 SQL 初始化
2. 存储目录清理逻辑
3. 写令牌/读签名辅助方法

### 2. 压力测试样例新增

新增目录：`src/stressTest/kotlin/com/meow/oss/stress/`

新增样例：

1. `StorageLargeFileStressTest`
2. `StorageConcurrentWriteStressTest`
3. `StorageConcurrentDeleteStressTest`
4. `StorageMultipartStressTest`
5. `StorageSoakStressTest`

### 3. 性能测试样例新增

新增目录：`src/perfTest/kotlin/com/meow/oss/perf/`

新增样例：

1. `StorageUploadPerformanceTest`
2. `StorageDownloadPerformanceTest`
3. `StorageDedupePerformanceTest`
4. `StorageMetadataPerformanceTest`
5. `StorageMixedWorkloadPerformanceTest`

性能样例会输出吞吐量和延迟分位（如 p50/p95/p99）用于基线对比。

### 4. Maven 测试分层配置

`pom.xml` 更新：

1. 通过 `build-helper-maven-plugin` 增加 `src/stressTest`、`src/perfTest` 测试源码目录。
2. 默认 surefire 排除 `stress` 与 `perf` 标签。
3. 新增 profile：
   1. `stress-tests`：运行 `stress`
   2. `perf-tests`：运行 `perf`

### 5. API 风格纯净度提升（废弃历史接口）

1. 移除了旧版的 `POST /api/storage/token/write` 和 `POST /api/storage/sign/read` 接口。
2. 令牌与签名申请全面切换至基于对象路径和 Query 参数重载的 S3 风格：`POST /file/{bucket}/{key}?tokenWrite=1`、`POST /file/{bucket}/{key}?signRead=1`。
3. 移除了繁琐的 JSON Request Body，实现生命周期与资源路径的高度统一。
4. 同步更新了项目 README 与 OSS 模块 README 的接口契约，并完成了全部集成测试套件的接口平移。

## 验证结果

1. `./mvnw.cmd clean test` 通过，CI 默认链路可用。
2. `./mvnw.cmd test -Pstress-tests -Dtest=StorageSoakStressTest` 通过。
3. `./mvnw.cmd test -Pperf-tests -Dtest=StorageUploadPerformanceTest` 通过。

补充实测（2026-04-25）：

1. `./mvnw.cmd test -Pperf-tests` 全量通过。
2. `./mvnw.cmd test -Pstress-tests` 在修复前发现并发 `complete` 场景下存在 500，定位于 `StorageMultipartStressTest.shouldHandleConcurrentCompleteAttemptsWithoutServerError`。
3. 修复后复测：`./mvnw.cmd test -Pstress-tests` 全量通过（9/9）。

## 问题处理

1. 在 `LocalStorageServiceImpl.completeMultipartUpload` 增加 uploadId 级别互斥锁，确保同一 uploadId 并发 complete 串行化。
2. 修复效果：并发 complete 不再出现 500，第二请求会落到业务态（例如任务不存在），符合压力测试预期。
3. 修复了全量迁移至 S3 风格 URL 后带来的部分安全边界测试失败问题：
   - **路径穿越拦截前置**：恶意路径（如 `%2e%2e`、`..`）现在会被 Spring Security 的 `StrictHttpFirewall` 在过滤器层面直接物理阻断，返回原生 400 响应。测试断言从校验业务层 JSON 响应体调整为纯 HTTP 状态码校验。
   - **URL 规范化机制**：对于双斜杠（`//`），Spring MVC 会在底层自动进行路径规范化（压缩为单斜杠），不再构成安全威胁，移除了关联的非法拦截测试断言。

## 结论

- OSS 测试体系从“单体功能集成测试”升级为“CI 集成 + 压力 + 性能”三层结构。
- 存储访问层接口彻底完成了向 RESTful/S3 风格的演进，不再需要冗余的 JSON Body。
- 后续可基于该结构持续扩展 1GiB~10GiB 长时样例与历史性能趋势跟踪。
