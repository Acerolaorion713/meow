# 2026-05-12 - OSS 断点续传与 GC

## 目标

1. 增加 multipart 断点续传接口。
2. 增加过期分片上传与孤儿资源清理能力。

## 主要改动

1. 新增 `GET /file/{bucket}/{key}?uploadId=...&parts=1` 返回已上传分片列表与进度。
2. 新增管理员 GC 接口 `POST /api/storage/admin/gc`，支持清理过期 upload 与未引用分片/清单。
3. 增加定时 GC 调度与配置项。
4. 完善 GC 与断点续传的集成测试。

## 测试覆盖

1. `StorageMultipartIntegrationTest` 增加 resume 查询用例。
2. `StorageGcIntegrationTest` 验证过期 upload 清理。
3. `StorageSecurityIntegrationTest` 验证 GC 权限控制。

## 结论

1. 断点续传和 GC 能力已可用。
2. 相关文档与配置保持同步。
