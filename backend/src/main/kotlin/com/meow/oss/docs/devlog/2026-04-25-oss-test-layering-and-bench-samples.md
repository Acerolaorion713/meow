# Devlog - 2026-04-25 - OSS 测试分层与压测样例落地

## 目标

- 将 OSS 现有功能集成测试从单文件拆分为可维护的专题文件。
- 新增压力测试与性能测试样例，形成分层测试结构。
- 保证默认 CI 只跑功能集成，压力/性能测试按需执行。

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

## 验证结果

1. `./mvnw.cmd clean test` 通过，CI 默认链路可用。
2. `./mvnw.cmd test -Pstress-tests -Dtest=StorageSoakStressTest` 通过。
3. `./mvnw.cmd test -Pperf-tests -Dtest=StorageUploadPerformanceTest` 通过。

补充实测（2026-04-25）：

1. `./mvnw.cmd test -Pperf-tests` 全量通过。
2. `./mvnw.cmd test -Pstress-tests` 发现并发 `complete` 场景下存在 500，定位于 `StorageMultipartStressTest.shouldHandleConcurrentCompleteAttemptsWithoutServerError`。

## 已知问题

1. 并发完成同一 `uploadId` 时，服务端当前仍可能抛出 500。
2. 该问题属于并发一致性缺口，建议后续在服务层加状态机保护（幂等完成或显式冲突码），并补充对应回归测试。

## 结论

- OSS 测试体系从“单体功能集成测试”升级为“CI 集成 + 压力 + 性能”三层结构。
- 后续可基于该结构持续扩展 1GiB~10GiB 长时样例与历史性能趋势跟踪。
