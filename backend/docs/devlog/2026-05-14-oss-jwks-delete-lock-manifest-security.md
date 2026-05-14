# 2026-05-14 - OSS JWKS 轮换、删除锁、manifest 发布与安全回归

## 目标

1. 修复 JWKS force refresh 在缓存 TTL 未过期时没有真正重新加载的问题。
2. 将 DeleteObject 纳入同一 bucket/key 的对象级事务锁。
3. 对齐 manifest 发布实现与文档：优先原子移动，不支持时 fallback。
4. 明确 uploadPart 的事务限制，并通过 e2e/integrity 补偿验证。
5. 补齐 raw encoded key 的 MockMvc 与真实 HTTP 覆盖。

## 主要改动

1. `JwksKeyProvider.getKey(forceRefresh = true)` 会绕过未过期缓存，强制 `loadJwks()`。
2. `deleteObject` 在 normalize bucket/key 后、查询 `object_meta` 前调用 `lockObjectKey`，与 PUT、multipart complete 一起串行化同 key 竞争。
3. manifest 写入改为临时文件发布 helper：优先 `ATOMIC_MOVE + REPLACE_EXISTING`，遇到 `AtomicMoveNotSupportedException` 时 fallback 为 `REPLACE_EXISTING`。
4. `StorageController.extractObjectKey` 在 decode 前拦截 raw `%2e/%2f/%5c`；Service 继续校验 decoded path 段、反斜杠和残留危险编码。
5. `oss_e2e.py` 的 `key-validation` 增加危险 encoded key 场景和 DB 未落库检查。
6. `oss_stress.py` 增加 `same-key-put-delete-race` workload，验证并发 PUT/DELETE 不出现 500，终态只能是“对象不存在且 DB 无行”或“对象存在且内容来自合法 PUT payload”。

## 测试覆盖

1. `JwksKeyProviderTest`：临时 JWKS 文件从 old key 替换为 new key，TTL 未过期时 `forceRefresh = true` 能取到 new key。
2. `StorageFileMoveTest`：helper 发布 source 到 target，target 内容完整，source 不再存在。
3. `StorageKeyValidationIntegrationTest`：覆盖 `%2f`、`%5c`、`%2e%2e`、`%252e%252e`、大小写 `%2E%2E` 和组合穿越路径，且 DB 不写危险 key。
4. functional e2e 已覆盖 GC 权限、过期 multipart 清理、orphan manifest 清理、live multipart part 保留。
5. integrity runner 已覆盖 manifest JSON、`object_part` 连续性、part 文件存在与 hash、普通对象 orphan、manifest orphan 和 part orphan。
6. stress 保留 `gc-with-residue-cleanup`，并新增同 key PUT/DELETE race validation。

## 验证结果

1. `.\mvnw.cmd test`：通过，51 tests，0 failures。
2. `python -m py_compile scripts\e2e\oss_e2e.py scripts\e2e\oss_stress.py scripts\e2e\oss_integrity.py`：通过（pycache 指向 `target\pycache`）。

## 结论

OSS 写令牌轮换、同 key 删除竞争、manifest 发布和 encoded key 安全覆盖已与实现对齐。`uploadPart` 仍不声明 DB + 文件系统单事务严格原子，后续可继续增强失败补偿、事务边界和 orphan part 自动清理。
