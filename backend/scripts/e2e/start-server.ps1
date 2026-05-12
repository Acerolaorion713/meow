param(
  [string]$PgHost = "localhost",
  [string]$PgPort = "5432",
  [string]$PgUser = "postgres",
  [string]$PgPassword = "",
  [int]$ServerPort = 18080
)

$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force "target/e2e-reports" | Out-Null

$env:SPRING_PROFILES_ACTIVE = "e2e"
$env:MEOW_E2E_SERVER_PORT = "$ServerPort"
$env:MEOW_E2E_DB_URL = "jdbc:postgresql://${PgHost}:${PgPort}/meow_e2e"
$env:MEOW_E2E_DB_USERNAME = $PgUser
$env:MEOW_E2E_DB_PASSWORD = $PgPassword
$env:MEOW_E2E_STORAGE_DB_URL = "jdbc:postgresql://${PgHost}:${PgPort}/meow_storage_e2e"
$env:MEOW_E2E_STORAGE_DB_USERNAME = $PgUser
$env:MEOW_E2E_STORAGE_DB_PASSWORD = $PgPassword
$env:MEOW_E2E_STORAGE_BASE_PATH = "./target/e2e-storage"
$env:MEOW_E2E_STORAGE_TEMP_PATH = "./target/e2e-temp"
$env:MEOW_E2E_JWT_ISSUER = "meow-server-e2e"
$env:MEOW_E2E_JWT_SECRET = "TestSecretKeyForJwtNeedsAtLeast32Chars123456"
$env:MEOW_E2E_STORAGE_TOKEN_SECRET = "TestStorageTokenSecretNeedsAtLeast32Chars123"
$env:MEOW_E2E_OSS_WRITE_TOKEN_ISSUER = "meow-oss-e2e"
$env:MEOW_E2E_OSS_WRITE_TOKEN_KID = "e2e-key-1"
$env:MEOW_E2E_OSS_WRITE_TOKEN_PRIVATE_KEY_PEM = "file:./e2e/keys/oss-private.pem"
$env:MEOW_E2E_OSS_WRITE_TOKEN_JWKS_URL = "file:./e2e/keys/oss-jwks.json"

$stdout = "target/e2e-reports/server.out.log"
$stderr = "target/e2e-reports/server.err.log"
$proc = Start-Process -FilePath ".\mvnw.cmd" -ArgumentList @("spring-boot:run", "-Dspring-boot.run.profiles=e2e") -NoNewWindow -PassThru -RedirectStandardOutput $stdout -RedirectStandardError $stderr
$proc.Id | Set-Content "target/e2e-reports/server.pid"

$deadline = (Get-Date).AddSeconds(90)
$ready = $false
while ((Get-Date) -lt $deadline) {
  Start-Sleep -Milliseconds 1500
  try {
    $r = Invoke-WebRequest -Uri "http://localhost:$ServerPort/v3/api-docs" -Method GET -TimeoutSec 3 -UseBasicParsing
    if ($r.StatusCode -eq 200) { $ready = $true; break }
  } catch {}
  if ($proc.HasExited) { break }
}

if (-not $ready) {
  if (Test-Path $stderr) {
    Write-Host "=== server.err.log ==="
    Get-Content $stderr -Tail 200
  }
  throw "Server startup timeout or process exited."
}

Write-Host "Server started, pid=$($proc.Id), port=$ServerPort"
