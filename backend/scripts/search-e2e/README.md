# Search API E2E

Runs a black-box Search API check against PostgreSQL and a real backend process.

```bash
python3 backend/scripts/search-e2e/run_e2e.py \
  --start-db \
  --start-backend \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

Report:

```text
backend/target/search-e2e-reports/search-api-e2e-report.json
```

The suite creates searchable tutorials through the Creator authoring flow instead of SQL seeding tutorial rows. It expects the current flow: draft creation, source write, raw video upload/transcode, READY video, submit review, admin approval, then PUBLISHED search visibility.
