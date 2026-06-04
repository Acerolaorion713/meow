# Admin Review API E2E

Runs the admin review center black-box flow against PostgreSQL and a Spring Boot backend.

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

The suite uses `MEOW_MEDIA_ENABLED=false` so transcode runs through the local fallback path. It writes:

```text
backend/target/admin-review-e2e-reports/admin-review-api-e2e-report.json
```
