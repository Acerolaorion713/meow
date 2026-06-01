# Creator Authoring E2E

Runs the creator authoring black-box flow against a real Spring Boot backend and PostgreSQL e2e databases.

```bash
python3 backend/scripts/creator-e2e/run_e2e.py \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password funare \
  --start-db \
  --start-backend
```

The runner sets `MEOW_MEDIA_ENABLED=false`, so the authoring transcode endpoint exercises the local fallback path and still verifies a READY primary video. It writes the JSON report to:

```text
backend/target/creator-e2e-reports/creator-api-e2e-report.json
```
