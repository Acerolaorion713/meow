$ErrorActionPreference = "Stop"
$dirs = @(
  "target/e2e-storage",
  "target/e2e-temp",
  "target/e2e-downloads",
  "target/e2e-reports"
)
foreach ($d in $dirs) {
  if (Test-Path $d) { Remove-Item -LiteralPath $d -Recurse -Force }
  New-Item -ItemType Directory -Force -Path $d | Out-Null
}
Write-Host "FS cleaned"
