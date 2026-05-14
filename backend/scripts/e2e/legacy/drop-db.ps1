param(
  [string]$PgHost = "localhost",
  [string]$PgPort = "5432",
  [string]$PgUser = "postgres",
  [string]$PgPassword = "",
  [string]$MainDb = "meow_e2e",
  [string]$StorageDb = "meow_storage_e2e"
)

$ErrorActionPreference = "Stop"
$env:PGPASSWORD = $PgPassword

function Try-Drop([string]$db) {
  try {
    psql -h $PgHost -p $PgPort -U $PgUser -d postgres -v ON_ERROR_STOP=1 -c "DROP DATABASE IF EXISTS $db WITH (FORCE);" | Out-Null
  } catch {
    psql -h $PgHost -p $PgPort -U $PgUser -d postgres -v ON_ERROR_STOP=1 -c "DROP DATABASE IF EXISTS $db;" | Out-Null
  }
}

try {
  Try-Drop $MainDb
  Try-Drop $StorageDb
  Write-Host "DB dropped: $MainDb, $StorageDb"
} finally {
  Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}
