param(
  [string]$BaseUrl = "http://localhost:18080",
  [string]$JwtSecret = "TestSecretKeyForJwtNeedsAtLeast32Chars123456",
  [string]$StorageTokenSecret = "TestStorageTokenSecretNeedsAtLeast32Chars123",
  [string]$OssIssuer = "meow-oss-e2e",
  [string]$OssKid = "e2e-key-1",
  [string]$PgHost = "localhost",
  [string]$PgPort = "5432",
  [string]$PgUser = "postgres",
  [string]$PgPassword = ""
)

$ErrorActionPreference = "Stop"
$reportDir = "target/e2e-reports"
$dlDir = "target/e2e-downloads"
New-Item -ItemType Directory -Force $reportDir, $dlDir | Out-Null

function Gen-AccessToken([string]$role = "USER") {
  java -cp scripts/e2e E2eTokenTool access-token --secret $JwtSecret --issuer "meow-server-e2e" --user-id 1 --username "oss_e2e" --role $role --ttl 3600
}
function Gen-WriteToken([string]$bucket, [string]$key, [int]$ttl = 300) {
  java -cp scripts/e2e E2eTokenTool write-token --private-key "e2e/keys/oss-private.pem" --issuer $OssIssuer --kid $OssKid --bucket $bucket --key $key --ttl $ttl
}
function Gen-ReadSign([string]$bucket, [string]$key, [long]$expires) {
  java -cp scripts/e2e E2eTokenTool read-sign --secret $StorageTokenSecret --bucket $bucket --key $key --expires $expires
}
function Sha256Hex([byte[]]$b) {
  $sha = [System.Security.Cryptography.SHA256]::Create()
  ($sha.ComputeHash($b) | ForEach-Object { $_.ToString("x2") }) -join ""
}
function Invoke-Req([string]$method, [string]$url, [hashtable]$headers, [byte[]]$body = $null, [string]$outFile = $null) {
  $req = [System.Net.Http.HttpRequestMessage]::new([System.Net.Http.HttpMethod]::$method, $url)
  $contentType = $null
  if ($headers) {
    foreach ($k in $headers.Keys) {
      if ($k -ieq "Content-Type") {
        $contentType = [string]$headers[$k]
      } else {
        $req.Headers.TryAddWithoutValidation($k, [string]$headers[$k]) | Out-Null
      }
    }
  }
  if ($body -ne $null) {
    $req.Content = [System.Net.Http.ByteArrayContent]::new($body)
    if (-not [string]::IsNullOrWhiteSpace($contentType)) {
      $req.Content.Headers.ContentType = [System.Net.Http.Headers.MediaTypeHeaderValue]::Parse($contentType)
    }
  }
  $client = [System.Net.Http.HttpClient]::new()
  try {
    $resp = $client.SendAsync($req).Result
    $bytes = $resp.Content.ReadAsByteArrayAsync().Result
    if ($outFile) { [IO.File]::WriteAllBytes($outFile, $bytes) }
    $txt = [Text.Encoding]::UTF8.GetString($bytes)
    [pscustomobject]@{Status = [int]$resp.StatusCode; Headers = $resp.Headers; Body = $txt; Bytes = $bytes }
  } catch {
    $msg = $_.Exception.Message
    $bytes = [Text.Encoding]::UTF8.GetBytes($msg)
    [pscustomobject]@{Status = 0; Headers = $null; Body = $msg; Bytes = $bytes }
  } finally {
    $client.Dispose()
    $req.Dispose()
  }
}

$results = @()
function Add-Result($name, $ok, $detail) {
  $script:results += [pscustomobject]@{scenario = $name; pass = $ok; detail = $detail }
  $statusText = if ($ok) { "PASS" } else { "FAIL" }
  Write-Host "$statusText - $name"
}

$userToken = Gen-AccessToken "USER"
$adminToken = Gen-AccessToken "ADMIN"
$authUser = @{"Authorization" = "Bearer $userToken" }
$authAdmin = @{"Authorization" = "Bearer $adminToken" }

try {
  $k1 = "e2e/hello.txt"; $c1 = [Text.Encoding]::UTF8.GetBytes("hello-e2e")
  $wt1 = Gen-WriteToken "public" $k1
  $r = Invoke-Req "Put" "$BaseUrl/file/public/$k1" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wt1; "Content-Type" = "text/plain" } $c1
  $m = Invoke-Req "Get" "$BaseUrl/file/public/$k1?meta=1" $null
  $mj = $m.Body | ConvertFrom-Json
  $d = Invoke-Req "Get" "$BaseUrl/file/public/$k1" $null
  $rg = Invoke-Req "Get" "$BaseUrl/file/public/$k1" @{"Range" = "bytes=0-4" }
  $hd = Invoke-Req "Head" "$BaseUrl/file/public/$k1" $null
  Add-Result "public-small-file" ($r.Status -eq 200 -and $mj.code -eq 0 -and $mj.data.key -eq $k1 -and $mj.data.size -eq $c1.Length -and $d.Body -eq "hello-e2e" -and $rg.Status -eq 206 -and ([Text.Encoding]::UTF8.GetString($rg.Bytes) -eq "hello") -and $hd.Status -eq 200) "public"

  $k2 = "e2e/secret.txt"; $c2 = [Text.Encoding]::UTF8.GetBytes("private-e2e")
  $wt2 = Gen-WriteToken "private" $k2
  $up2 = Invoke-Req "Put" "$BaseUrl/file/private/$k2" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wt2 } $c2
  $noSign = Invoke-Req "Get" "$BaseUrl/file/private/$k2" $null
  $expires = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds() + 300
  $sign = Gen-ReadSign "private" $k2 $expires
  $okRead = Invoke-Req "Get" "$BaseUrl/file/private/$k2?expires=$expires&sign=$sign" $null
  $tamperKey = Invoke-Req "Get" "$BaseUrl/file/private/e2e/secret-evil.txt?expires=$expires&sign=$sign" $null
  $tamperExp = Invoke-Req "Get" "$BaseUrl/file/private/$k2?expires=$($expires+10)&sign=$sign" $null
  $noSign2 = Invoke-Req "Get" "$BaseUrl/file/private/$k2?expires=$expires" $null
  $noExp = Invoke-Req "Get" "$BaseUrl/file/private/$k2?sign=$sign" $null
  Add-Result "private-sign-read" ($up2.Status -eq 200 -and $noSign.Status -eq 401 -and $okRead.Status -eq 200 -and $tamperKey.Status -eq 401 -and $tamperExp.Status -eq 401 -and $noSign2.Status -eq 401 -and $noExp.Status -eq 401) "private"

  $wta = Gen-WriteToken "public" "e2e/scope-a.txt"
  $s1 = Invoke-Req "Put" "$BaseUrl/file/public/e2e/scope-b.txt" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wta } ([Text.Encoding]::UTF8.GetBytes("x"))
  $s2 = Invoke-Req "Put" "$BaseUrl/file/private/e2e/scope-a.txt" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wta } ([Text.Encoding]::UTF8.GetBytes("x"))
  Add-Result "write-token-scope" ($s1.Status -eq 401 -and $s2.Status -eq 401) "scope"

  $k4 = "e2e/multipart.bin"; $size = 3 * 1024 * 1024
  $bytes = New-Object byte[] $size; (New-Object Random 7).NextBytes($bytes)
  $hash = Sha256Hex $bytes
  $wt4 = Gen-WriteToken "public" $k4
  $init = Invoke-Req "Post" "$BaseUrl/file/public/$k4?uploads=1&totalSize=$size&fileHash=$hash" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wt4 }
  $uploadId = (($init.Body | ConvertFrom-Json).data.uploadId)
  for ($i = 0; $i -lt 3; $i++) { $start = $i * 1024 * 1024; $part = $bytes[$start..($start + 1024 * 1024 - 1)]; $null = Invoke-Req "Put" "$BaseUrl/file/public/$k4?uploadId=$uploadId&partNumber=$($i+1)" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wt4 } $part }
  $parts = Invoke-Req "Get" "$BaseUrl/file/public/$k4?uploadId=$uploadId&parts=1&detail=1" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wt4 }
  $complete = Invoke-Req "Post" "$BaseUrl/file/public/$k4?uploadId=$uploadId&complete=1" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wt4 }
  $meta4 = Invoke-Req "Get" "$BaseUrl/file/public/$k4?meta=1" $null
  $range4 = Invoke-Req "Get" "$BaseUrl/file/public/$k4" @{"Range" = "bytes=1048570-1048580" }
  $f4 = "$dlDir/multipart.bin"; $null = Invoke-Req "Get" "$BaseUrl/file/public/$k4" $null $null $f4
  $hashDown = Sha256Hex ([IO.File]::ReadAllBytes($f4))
  Add-Result "multipart-flow" ($init.Status -eq 200 -and $complete.Status -eq 200 -and (($parts.Body | ConvertFrom-Json).data.uploadedParts -eq 3) -and (($meta4.Body | ConvertFrom-Json).data.size -eq $size) -and $range4.Status -eq 206 -and $hashDown -eq $hash) "multipart"

  $del = Invoke-Req "Delete" "$BaseUrl/file/public/$k1" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wt1 }
  $get404 = Invoke-Req "Get" "$BaseUrl/file/public/$k1" $null
  $meta404 = Invoke-Req "Get" "$BaseUrl/file/public/$k1?meta=1" $null
  Add-Result "delete" ($del.Status -eq 200 -and $get404.Status -eq 404 -and $meta404.Status -eq 404) "delete"

  $gcUser = Invoke-Req "Post" "$BaseUrl/api/storage/admin/gc" $authUser
  $gcAdmin = Invoke-Req "Post" "$BaseUrl/api/storage/admin/gc" $authAdmin
  if ($gcAdmin.Status -eq 200) {
    $gcJson = $gcAdmin.Body | ConvertFrom-Json
  } else {
    $gcJson = $null
  }
  Add-Result "admin-gc" ($gcUser.Status -eq 403 -and $gcAdmin.Status -eq 200 -and $gcJson.code -eq 0) "gc"

  $wInv = Gen-WriteToken "evil" "bad.txt"
  $inv1 = Invoke-Req "Put" "$BaseUrl/file/evil/bad.txt" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wInv } ([Text.Encoding]::UTF8.GetBytes("x"))
  $wDot = Gen-WriteToken "public" "../evil.txt"
  $inv2 = Invoke-Req "Put" "$BaseUrl/file/public/%2e%2e/evil.txt" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wDot } ([Text.Encoding]::UTF8.GetBytes("x"))
  $dummyWriteToken = Gen-WriteToken "public" "dummy.txt"
  $inv3 = Invoke-Req "Put" "$BaseUrl/file/public/%20" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $dummyWriteToken } ([Text.Encoding]::UTF8.GetBytes("x"))
  Add-Result "key-validation" ($inv1.Status -eq 400 -and $inv2.Status -eq 400 -and $inv3.Status -eq 400) "key"

  $da = "e2e/dedupe-a.txt"; $db = "e2e/dedupe-b.txt"; $dc = [Text.Encoding]::UTF8.GetBytes("same-content-e2e")
  $wda = Gen-WriteToken "public" $da; $wdb = Gen-WriteToken "public" $db
  $null = Invoke-Req "Put" "$BaseUrl/file/public/$da" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wda } $dc
  $null = Invoke-Req "Put" "$BaseUrl/file/public/$db" @{"Authorization" = "Bearer $userToken"; "X-Write-Token" = $wdb } $dc
  $env:PGPASSWORD = $PgPassword
  $sql = "SELECT object_key,file_hash,physical_path FROM object_meta WHERE bucket_name='public' AND object_key IN ('e2e/dedupe-a.txt','e2e/dedupe-b.txt') ORDER BY object_key;"
  $rows = psql -h $PgHost -p $PgPort -U $PgUser -d meow_storage_e2e -At -F '|' -c $sql
  Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
  $records = @($rows | ForEach-Object {
      $cols = $_ -split '\|'
      [pscustomobject]@{
        key  = $cols[0]
        hash = $cols[1]
        path = $cols[2]
      }
    })
  Add-Result "dedupe-basic" ($records.Count -eq 2 -and $records[0].hash -eq $records[1].hash -and $records[0].path -eq $records[1].path) "dedupe"
}
catch {
  Add-Result "unexpected-error" $false $_.Exception.Message
}

$failedScenarios = @($results | Where-Object { $_.pass -ne $true })
$passedScenarios = @($results | Where-Object { $_.pass -eq $true })

$summary = [pscustomobject]@{
  startedAt  = (Get-Date).AddMinutes(-1).ToString("s")
  finishedAt = (Get-Date).ToString("s")
  total      = $results.Count
  passed     = $passedScenarios.Count
  failed     = $failedScenarios.Count
  scenarios  = $results
}
$summary | ConvertTo-Json -Depth 8 | Set-Content "$reportDir/e2e-report.json" -Encoding UTF8
($results | ForEach-Object {
  $statusText = if ($_.pass) { "PASS" } else { "FAIL" }
  "$($_.scenario): $statusText | $($_.detail)"
}) | Set-Content "$reportDir/e2e-report.txt" -Encoding UTF8
if ($failedScenarios.Count -gt 0) {
  Write-Host "E2E failed, see target/e2e-reports/e2e-report.txt"
  exit 1
}
Write-Host "E2E PASS"
exit 0
