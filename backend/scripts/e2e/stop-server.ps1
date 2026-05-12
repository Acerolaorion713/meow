$ErrorActionPreference = "Stop"
$pidFile = "target/e2e-reports/server.pid"

if (!(Test-Path $pidFile)) {
  Write-Host "No pid file"
  exit 0
}

$serverPid = Get-Content $pidFile | Select-Object -First 1

if ($serverPid) {
  $process = Get-Process -Id ([int]$serverPid) -ErrorAction SilentlyContinue
  if ($process) {
    Stop-Process -Id ([int]$serverPid) -Force -ErrorAction SilentlyContinue
    Write-Host "Server stopped, pid=$serverPid"
  } else {
    Write-Host "Server process not found, pid=$serverPid"
  }
}

Remove-Item $pidFile -Force -ErrorAction SilentlyContinue