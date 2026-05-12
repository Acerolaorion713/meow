# OSS-only E2E

## Purpose
- Real OSS-only end-to-end tests.
- No calls to `/api/auth/register` or `/api/auth/login`.
- Keep real auth path: `Authorization: Bearer <accessToken>` + `X-Write-Token` + private `expires/sign`.

## Prerequisites
- JDK 17+
- PowerShell (PowerShell 7+ required for stress parallel workloads)
- PostgreSQL Server
- `psql` in PATH
- Local port `18080` is free

## One-command Run (functional e2e only)
```powershell
cd backend
./scripts/e2e/run-all.ps1 -PgUser postgres -PgPassword "xxx" -SkipStress
```

## Full Run (functional e2e + default light stress)
```powershell
./scripts/e2e/run-all.ps1 -PgUser postgres -PgPassword "xxx"
```

## Keep Environment For Debug
```powershell
./scripts/e2e/run-all.ps1 -PgUser postgres -PgPassword "xxx" -KeepEnv
```

## Manual Steps
1. `./scripts/e2e/check-env.ps1`
2. `./scripts/e2e/clean-fs.ps1`
3. `./scripts/e2e/init-db.ps1`
4. `./scripts/e2e/prepare-keys.ps1`
5. `./scripts/e2e/start-server.ps1`
6. `./scripts/e2e/run-oss-e2e.ps1`
7. `./scripts/e2e/stop-server.ps1`

## Databases
- `meow_e2e`
- `meow_storage_e2e`
- Schema init files:
  - `src/main/resources/sql/schema.sql`
  - `src/main/resources/sql/schema-storage.sql`
- Default cleanup drops e2e databases.

## File System
- `target/e2e-storage`
- `target/e2e-temp`
- `target/e2e-downloads`
- `target/e2e-reports`
- Never deletes `data/storage` or `data/temp`.

## Keys
- `e2e/keys/oss-private.pem`
- `e2e/keys/oss-jwks.json`
- E2E only, never for production.

## Stress Parameters
- `Workload`
- `Concurrency`
- `RequestsPerWorker`
- `FileSizeKb`
- `MultipartFileSizeMb`
- `PartSizeMb`
- `DurationSeconds`

## Report and Cleanup Behavior
- `run-all` cleans `target/e2e-*` before run.
- Default final cleanup removes:
  - `target/e2e-storage`
  - `target/e2e-temp`
  - `target/e2e-downloads`
- Default final cleanup keeps:
  - `target/e2e-reports`
- `-KeepEnv` keeps DB, FS, and logs.

## Notes
- Stress here is script-level load testing for local/CI regression.
- For heavy load, enable larger params manually (for example `Concurrency=50/100`, `MultipartFileSizeMb=128/512`).
