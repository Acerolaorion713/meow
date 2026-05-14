param(
  [string]$PgHost = "localhost",
  [int]$PgPort = 5432,
  [string]$PgUser = "postgres",
  [string]$PgPassword = "",
  [int]$ServerPort = 18080,
  [switch]$SkipStress,
  [switch]$KeepEnv
)

$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$pythonScript = Join-Path $scriptDir "run-all.py"

$argsList = @(
  $pythonScript,
  "--pg-host", $PgHost,
  "--pg-port", "$PgPort",
  "--pg-user", $PgUser,
  "--pg-password", $PgPassword,
  "--server-port", "$ServerPort"
)

if ($SkipStress) { $argsList += "--skip-stress" }
if ($KeepEnv) { $argsList += "--keep-env" }

python @argsList
exit $LASTEXITCODE
