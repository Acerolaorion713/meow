param(
  [switch]$PreserveReports
)

$ErrorActionPreference = "Stop"

$dirs = @(
  "target/e2e-storage",
  "target/e2e-temp",
  "target/e2e-downloads"
)
if (-not $PreserveReports) {
  $dirs += "target/e2e-reports"
}

foreach ($d in $dirs) {
  if (Test-Path $d) { Remove-Item -LiteralPath $d -Recurse -Force }
  New-Item -ItemType Directory -Force -Path $d | Out-Null
}

if ($PreserveReports -and -not (Test-Path "target/e2e-reports")) {
  New-Item -ItemType Directory -Force -Path "target/e2e-reports" | Out-Null
}

Write-Host "FS cleaned"
