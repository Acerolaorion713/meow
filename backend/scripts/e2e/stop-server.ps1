$ErrorActionPreference = "Stop"
$pidFile = "target/e2e-reports/server.pid"
if (!(Test-Path $pidFile)) { Write-Host "No pid file"; exit 0 }
$pid = Get-Content $pidFile | Select-Object -First 1
if ($pid) {
  $p = Get-Process -Id $pid -ErrorAction SilentlyContinue
  if ($p) {
    Stop-Process -Id $pid -Force -ErrorAction SilentlyContinue
  }
}
Remove-Item $pidFile -Force -ErrorAction SilentlyContinue
Write-Host "Server stopped"
