param(
  [string]$PgHost = "localhost",
  [string]$PgPort = "5432",
  [string]$PgUser = "postgres",
  [string]$PgPassword = "",
  [int]$ServerPort = 18080,
  [switch]$SkipStress,
  [switch]$KeepEnv
)

$ErrorActionPreference = "Stop"
if (-not (Test-Path ".\mvnw.cmd")) {
  if (Test-Path ".\backend\mvnw.cmd") { Set-Location ".\backend" }
}
if (-not (Test-Path ".\mvnw.cmd")) { throw "Please run from backend/" }

try {
  ./scripts/e2e/check-env.ps1 -PgHost $PgHost -PgPort $PgPort -PgUser $PgUser -PgPassword $PgPassword -ServerPort $ServerPort
  ./scripts/e2e/clean-fs.ps1
  ./scripts/e2e/init-db.ps1 -PgHost $PgHost -PgPort $PgPort -PgUser $PgUser -PgPassword $PgPassword
  ./scripts/e2e/prepare-keys.ps1
  ./scripts/e2e/start-server.ps1 -PgHost $PgHost -PgPort $PgPort -PgUser $PgUser -PgPassword $PgPassword -ServerPort $ServerPort
  ./scripts/e2e/run-oss-e2e.ps1 -BaseUrl "http://localhost:$ServerPort" -PgHost $PgHost -PgPort $PgPort -PgUser $PgUser -PgPassword $PgPassword
  if (-not $SkipStress) {
    ./scripts/e2e/run-oss-stress.ps1 -BaseUrl "http://localhost:$ServerPort" -PgHost $PgHost -PgPort $PgPort -PgUser $PgUser -PgPassword $PgPassword
  }
}
finally {
  ./scripts/e2e/stop-server.ps1
  if (-not $KeepEnv) {
    ./scripts/e2e/clean-fs.ps1 -PreserveReports
    ./scripts/e2e/drop-db.ps1 -PgHost $PgHost -PgPort $PgPort -PgUser $PgUser -PgPassword $PgPassword
  } else {
    Write-Host "KeepEnv enabled, DB/files/logs preserved."
  }
}
