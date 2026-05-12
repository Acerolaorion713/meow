param(
  [string]$PgHost = "localhost",
  [string]$PgPort = "5432",
  [string]$PgUser = "postgres",
  [string]$PgPassword = "",
  [int]$ServerPort = 18080
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path ".\mvnw.cmd")) {
  if (Test-Path ".\backend\mvnw.cmd") { Set-Location ".\backend" }
}
if (-not (Test-Path ".\mvnw.cmd")) { throw "Please run from backend/ (mvnw.cmd not found)." }

function Check-Cmd($name, $hint) {
  if (-not (Get-Command $name -ErrorAction SilentlyContinue)) {
    throw "$name not found. Fix: $hint"
  }
}

Check-Cmd "java" "Install JDK 17+ and add java to PATH"
Check-Cmd "javac" "Install JDK 17+ and add javac to PATH"
Check-Cmd "psql" "Install PostgreSQL client and add psql to PATH"

$null = java -version
$null = javac -version

$env:PGPASSWORD = $PgPassword
try {
  $null = psql -h $PgHost -p $PgPort -U $PgUser -d postgres -c "SELECT 1;"
} catch {
  throw "Cannot connect PostgreSQL. Check host/port/user/password and server status."
} finally {
  Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}

$used = Get-NetTCPConnection -LocalPort $ServerPort -State Listen -ErrorAction SilentlyContinue
if ($used) { throw "Port $ServerPort is occupied. Stop the process or choose another port." }

if (-not (Test-Path "src/main/resources/sql/schema.sql")) { throw "Missing src/main/resources/sql/schema.sql" }
if (-not (Test-Path "src/main/resources/sql/schema-storage.sql")) { throw "Missing src/main/resources/sql/schema-storage.sql" }

New-Item -ItemType Directory -Force target | Out-Null
$tmp = "target/.e2e-write-test"
"ok" | Set-Content $tmp
Remove-Item $tmp -Force

Write-Host "Environment OK"
Write-Host "PowerShell: $($PSVersionTable.PSVersion)"
