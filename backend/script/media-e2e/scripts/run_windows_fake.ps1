param(
  [string]$PgUser = "postgres",
  [string]$PgPassword = "",
  [string]$BackendUrl = "http://localhost:18080"
)

python "$PSScriptRoot\..\run_e2e.py" `
  --mode fake `
  --platform windows `
  --backend-url $BackendUrl `
  --start-db `
  --start-backend `
  --pg-user $PgUser `
  --pg-password $PgPassword
