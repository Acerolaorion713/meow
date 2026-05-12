# OSS E2E

The e2e core is implemented in Python and runs the real Spring Boot server with the `e2e` profile.
The PowerShell and shell files are thin entrypoints only.

## Windows

```powershell
cd backend
pip install -r scripts/e2e/requirements.txt
.\scripts\e2e\run-all.ps1 -PgUser postgres -PgPassword "funare" -SkipStress -KeepEnv
```

Use `py -3` or `python` with an official Python install. If `python` opens the Microsoft Store placeholder, install Python from python.org or use the Python launcher.

## Linux/macOS

```sh
cd backend
python3 -m pip install -r scripts/e2e/requirements.txt
./scripts/e2e/run-all.sh --pg-user postgres --pg-password funare --skip-stress --keep-env
```

If the wrappers are not executable, run `chmod +x scripts/e2e/run-all.sh mvnw`.

## What It Runs

- Creates `meow_e2e` and `meow_storage_e2e`.
- Applies `src/main/resources/sql/schema.sql` and `src/main/resources/sql/schema-storage.sql`.
- Ensures `e2e/keys/oss-private.pem` and `e2e/keys/oss-jwks.json` exist locally.
- Starts Spring Boot with `spring-boot:run -Dspring-boot.run.profiles=e2e`.
- Waits for `GET /v3/api-docs` to return 200.
- Runs OSS functional scenarios, then stress scenarios unless skipped.
- Stops Spring Boot in `finally`.

## Reports

- `target/e2e-reports/server.out.log`
- `target/e2e-reports/server.err.log`
- `target/e2e-reports/e2e-report.json`
- `target/e2e-reports/e2e-report.txt`
- `target/e2e-reports/stress-report.json`
- `target/e2e-reports/stress-report.txt`

Default cleanup drops e2e databases and removes `target/e2e-storage`, `target/e2e-temp`, and `target/e2e-downloads`.
Reports are preserved. `--keep-env` / `-KeepEnv` preserves DBs, files, and logs.

## Notes

- The scripts do not call `/api/auth/register` or `/api/auth/login`.
- Write operations use `Authorization: Bearer <accessToken>` and `X-Write-Token`.
- Private reads use `expires` and `sign`.
- Generated keys under `e2e/keys` are local e2e artifacts and must not be committed.
- Legacy PowerShell scripts under `scripts/e2e/legacy/` are deprecated and kept only for reference. Use `run-all.py`, `run-all.ps1`, or `run-all.sh`.
