# P0 API E2E

Black-box P0 API smoke suite using a real Spring Boot process, real HTTP requests, PostgreSQL schemas, and `/file/**` PUT/GET paths.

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

Reports are written to `backend/target/p0-e2e-reports/`; backend logs go to `backend/target/p0-e2e-logs/`.

This suite reuses the OSS E2E DB/schema/server helpers from `backend/scripts/e2e`. It seeds a READY video directly in PostgreSQL so it does not duplicate Media E2E or require a real media runtime.

The tutorial source assertion follows the private canonical model: `upload_tutorial_source` uploads to `/file/private/tutorials/{tutorialId}/source/{fileName}`, and Workspace must return a directly fetchable signed read URL rather than assuming `/file/public/**`.
