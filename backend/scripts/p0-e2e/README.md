# P0 API E2E

黑盒 P0 API 冒烟测试套件，使用真实的 Spring Boot 进程、真实 HTTP 请求、PostgreSQL schema 以及 `/file/**` PUT/GET 路径。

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

测试报告写入 `backend/target/p0-e2e-reports/`；后端日志写入 `backend/target/p0-e2e-logs/`。

本套件复用了 `backend/scripts/e2e` 中的 OSS E2E 数据库/schema/服务启动辅助脚本。它直接在 PostgreSQL 中植入一个 READY 状态的视频，因此无需重复 Media E2E 或依赖真实的媒体运行时。

教程源文件断言遵循私有权威模型：`upload_tutorial_source` 上传至 `/file/private/tutorials/{tutorialId}/source/{fileName}`，且 Workspace 必须返回可直接拉取的签名读取 URL，而非假定使用 `/file/public/**` 路径。
