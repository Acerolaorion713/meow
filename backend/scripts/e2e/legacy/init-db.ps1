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

function Invoke-Sql([string]$db, [string]$sql) {
  psql -h $PgHost -p $PgPort -U $PgUser -d $db -v ON_ERROR_STOP=1 -c $sql | Out-Null
}

try {
  try {
    Invoke-Sql "postgres" "DROP DATABASE IF EXISTS $MainDb WITH (FORCE);"
    Invoke-Sql "postgres" "DROP DATABASE IF EXISTS $StorageDb WITH (FORCE);"
  } catch {
    Write-Warning "DROP DATABASE ... WITH (FORCE) failed, fallback to plain DROP DATABASE IF EXISTS."
    Invoke-Sql "postgres" "DROP DATABASE IF EXISTS $MainDb;"
    Invoke-Sql "postgres" "DROP DATABASE IF EXISTS $StorageDb;"
  }

  Invoke-Sql "postgres" "CREATE DATABASE $MainDb;"
  Invoke-Sql "postgres" "CREATE DATABASE $StorageDb;"

  psql -h $PgHost -p $PgPort -U $PgUser -d $MainDb -v ON_ERROR_STOP=1 -f "src/main/resources/sql/schema.sql" | Out-Null
  psql -h $PgHost -p $PgPort -U $PgUser -d $StorageDb -v ON_ERROR_STOP=1 -f "src/main/resources/sql/schema-storage.sql" | Out-Null

  Write-Host "DB initialized: $MainDb, $StorageDb"
} catch {
  throw "init-db failed. Ensure user '$PgUser' has CREATE/DROP DATABASE privileges. $($_.Exception.Message)"
} finally {
  Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}
