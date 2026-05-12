$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force "e2e/keys" | Out-Null
javac "scripts/e2e/E2eTokenTool.java"
if (!(Test-Path "e2e/keys/oss-private.pem") -or !(Test-Path "e2e/keys/oss-jwks.json")) {
  java -cp "scripts/e2e" E2eTokenTool gen-keys --kid "e2e-key-1" --private-out "e2e/keys/oss-private.pem" --jwks-out "e2e/keys/oss-jwks.json" | Out-Null
}
if (!(Test-Path "e2e/keys/oss-private.pem") -or !(Test-Path "e2e/keys/oss-jwks.json")) {
  throw "Key preparation failed"
}
Write-Host "Keys ready"
