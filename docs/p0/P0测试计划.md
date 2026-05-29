# P0 测试计划

## 正确性（Correctness）

默认的正确性测试覆盖位于 `src/test`，运行方式：

```bash
cd backend
./mvnw test
```

该套件覆盖了 API 契约、错误码、DataGateway 集成、Resource Control Plane、Home/Workspace DTO、进度（progress）、互动（interactions）和评论（comments）。性能测试和压力测试通过标签明确排除在默认 Surefire 执行之外。

## 性能测试（Perf）

性能测试位于 `backend/src/perfTest`，使用 `@Tag("perf")` 标签。

```bash
./mvnw test -Pperf-tests -Dtest=HomeFeedPerformanceTest
./mvnw test -Pperf-tests -Dtest=WorkspacePerformanceTest
```

指标以 `P0_METRIC` 格式输出：

- `avg`：平均延迟。
- `p50`：中位延迟。
- `p95`：第 95 百分位延迟。
- `p99`：第 99 百分位延迟。
- `max`：最慢请求。
- `throughput`：每秒完成的调用数。
- `errors`：非 2xx 响应数量。

性能测试不设固定的延迟门限。健全性门槛为零错误且响应结构有效。

## 压力测试（Stress）

压力测试位于 `backend/src/stressTest`，使用 `@Tag("stress")` 标签。

```bash
./mvnw test -Pstress-tests -Dtest=TutorialProgressStressTest,ResourceStableUrlStressTest,InteractionStressTest,CommentsStressTest
```

覆盖范围：

- 进度（progress）并发 upsert 及 `(user_id, tutorial_id)` 唯一约束。
- 稳定的 Resource URL 上传会话复用。
- 点赞/收藏/关注并发幂等性。
- 评论/回复并发创建及列表行为。

## 黑盒 P0 E2E

```bash
python3 -m venv backend/target/p0-e2e-venv
backend/target/p0-e2e-venv/bin/python -m pip install --upgrade pip
backend/target/p0-e2e-venv/bin/python -m pip install -r backend/scripts/e2e/requirements.txt

backend/target/p0-e2e-venv/bin/python backend/scripts/p0-e2e/run_e2e.py \
  --start-db \
  --start-backend \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

该套件运行真实的后端进程、真实的 HTTP 请求、PostgreSQL schema 及 `/file/**` 上传路径。覆盖了注册/登录、头像/源文件/封面上传、Home、Workspace、进度、继续学习、点赞/收藏/关注、评论、Resource Control Plane 以及无效 Authorization。

它不会重复 Media E2E 的内容。它直接植入 READY 状态的播放记录，将真实的媒体运行时验证留给 `backend/scripts/media-e2e`。

## CI

性能测试、压力测试和 P0 E2E 均为手动套件。除非明确要求，否则不应将其加入默认的 CI 阻断流水线。
