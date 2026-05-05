# Devlog - 2026-05-05 - OSS 大文件流式测试补充

## 目标

- 增加大文件流式压测与性能测试样例，避免超大 byte[] 造成内存问题。
- 明确大文件测试开关与运行方式。

## 主要改动

### 1. 大文件流式测试样例

- 新增压力测试：`StorageLargeFileStreamingStressTest`
- 新增性能测试：`StorageLargeFileStreamingPerformanceTest`
- 新增公共辅助：`LargeFileTestSupport`（GiB 开关解析与稀疏临时文件生成）

### 2. 文档更新

- 在后端 README 中补充大文件流式测试说明与 Testcontainers 计划说明。
- 说明 stress/perf 默认跳过大文件测试，需显式开关启用。

## 测试覆盖

- 1GiB 流式压力测试（H2）：通过
- 1GiB 流式性能测试（H2）：通过

## 结论

- 大文件流式样例已落地，可按 1/5/10 GiB 级别通过开关启用。
- 默认测试链路不会误触发大文件测试，避免影响 CI 时长。
