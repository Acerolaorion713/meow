# Community API E2E

Black-box E2E for the community directory and detail APIs used by the real frontend community pages.

It starts or targets a real Spring Boot backend, uses real PostgreSQL databases, and talks only through HTTP APIs for auth, community creation, listing, detail, follow/unfollow, tutorial authoring uploads, and the community tutorial feed.

## Difference From P0 E2E

`p0-e2e` is a broad playback/home/workspace/resource smoke suite. This suite is scoped to the frontend community contract:

- `GET /api/communities/overview`
- `GET /api/communities`
- `POST /api/communities`
- `GET /api/communities/{idOrSlug}`
- `GET /api/communities/{idOrSlug}/tutorials`
- `POST /api/communities/{idOrSlug}/follow`
- `DELETE /api/communities/{idOrSlug}/follow`

The suite has its own entry point and report path, so it does not change the P0 E2E flow.

## Run

```bash
python3 -m venv backend/target/community-e2e-venv
backend/target/community-e2e-venv/bin/python -m pip install --upgrade pip
backend/target/community-e2e-venv/bin/python -m pip install -r backend/scripts/e2e/requirements.txt

backend/target/community-e2e-venv/bin/python backend/scripts/community-e2e/run_e2e.py \
  --start-db \
  --start-backend \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

To run against an already started backend:

```bash
python3 backend/scripts/community-e2e/run_e2e.py \
  --backend-url http://localhost:18082 \
  --pg-host localhost \
  --pg-port 5432 \
  --pg-user postgres \
  --pg-password "$PGPASSWORD" \
  --verbose
```

## Environment

The script defaults these values for local E2E only:

- `MEOW_MEDIA_ENABLED=false`
- `MEOW_BOOTSTRAP_ADMIN_ENABLED=true`
- `MEOW_BOOTSTRAP_ADMIN_USERNAME=e2e-admin`
- `MEOW_BOOTSTRAP_ADMIN_EMAIL=e2e-admin@example.com`
- `MEOW_BOOTSTRAP_ADMIN_NICKNAME=E2E Admin`
- `MEOW_BOOTSTRAP_ADMIN_PASSWORD=e2e12345`

Do not reuse the default password outside disposable local E2E databases.

## Media Service

This suite does not require a real media service. It uploads tutorial source and raw video through the resource APIs, submits review, and calls admin approve. When media is disabled and approve cannot submit a media pipeline, the suite records that response and applies the same local E2E publishing fallback pattern used by P0 E2E so the community feed can be verified.

## Report

The JSON report is written to:

```text
backend/target/community-e2e-reports/community-api-e2e-report.json
```

The report includes:

- `status`
- `steps`
- `failedSteps`
- `startedAt`
- `finishedAt`
- `failures`
- `stepRecords`

Each HTTP step records method, path, HTTP status, API code when present, and the key assertion.

## Coverage Boundary

Python E2E covers the real HTTP chain, Spring Security, token and optional-auth behavior, front-end DTO shape, create/list/detail/follow/unfollow, and the tutorial feed happy path.

JVM tests remain responsible for branch-heavy coverage such as archived/deleted filtering, HOT ordering details, pagination edge cases, error-code branches, and DataGateway aggregation internals.

## Common Failures

- Backend startup failed: inspect `backend/target/community-e2e-logs/server.out.log` and `server.err.log`.
- PostgreSQL connection failed: check `--pg-*` options and `PGPASSWORD`.
- Admin bootstrap disabled: ensure `MEOW_BOOTSTRAP_ADMIN_ENABLED=true` or run with `--start-backend` so the script sets it.
- Optional auth downgraded invalid tokens: detail request with `Bearer invalid` must return 401.
- DTO shape mismatch: report will show which required field is missing.
- Tutorial approve did not publish: with media disabled the suite should use the local E2E publish fallback; with real media enabled, check media pipeline state.
