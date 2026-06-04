# 审核中心 API E2E

针对 PostgreSQL 和 Spring Boot 后端运行审核中心黑盒流程。

```bash
python3 backend/scripts/admin-review-e2e/run_e2e.py \
  --start-db \
  --start-backend \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

该套件使用 `MEOW_MEDIA_ENABLED=false`，因此转码会走本地 fallback 路径。报告写入：

```text
backend/target/admin-review-e2e-reports/admin-review-api-e2e-report.json
```
