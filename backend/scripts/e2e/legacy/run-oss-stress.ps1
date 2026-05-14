param(
  [string]$BaseUrl = "http://localhost:18080",
  [string]$Workload = "all",
  [int]$Concurrency = 10,
  [int]$RequestsPerWorker = 20,
  [int]$FileSizeKb = 64,
  [int]$MultipartFileSizeMb = 32,
  [int]$PartSizeMb = 1,
  [int]$DurationSeconds = 30,
  [string]$JwtSecret = "TestSecretKeyForJwtNeedsAtLeast32Chars123456",
  [string]$StorageTokenSecret = "TestStorageTokenSecretNeedsAtLeast32Chars123",
  [string]$PgHost = "localhost",
  [string]$PgPort = "5432",
  [string]$PgUser = "postgres",
  [string]$PgPassword = ""
)

$ErrorActionPreference = "Stop"
if ($PSVersionTable.PSVersion.Major -lt 7) {
  throw "run-oss-stress.ps1 requires PowerShell 7+ for real parallel workload execution."
}
New-Item -ItemType Directory -Force "target/e2e-reports" | Out-Null

$script:items = @()
$script:uploaded = 0L
$script:downloaded = 0L
$started = Get-Date

function Add-Metric([double]$lat, [int]$status, [int64]$bytes = 0) {
  $script:items += [pscustomobject]@{ lat = $lat; status = $status; bytes = $bytes }
}

function Invoke-Req([string]$Method, [string]$Url, [hashtable]$Headers, [byte[]]$Body = $null) {
  $t0 = Get-Date
  try {
    $params = @{
      Uri = $Url; Method = $Method; Headers = $Headers; UseBasicParsing = $true; TimeoutSec = 30; ErrorAction = "Stop"
    }
    if ($Body -ne $null) { $params["Body"] = $Body }
    $r = Invoke-WebRequest @params
    $lat = (New-TimeSpan $t0 (Get-Date)).TotalMilliseconds
    return [pscustomobject]@{ lat = $lat; status = [int]$r.StatusCode; bytes = [int64]$r.RawContentLength; body = $r.Content }
  } catch {
    $lat = (New-TimeSpan $t0 (Get-Date)).TotalMilliseconds
    $status = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode.value__ } else { 0 }
    return [pscustomobject]@{ lat = $lat; status = $status; bytes = 0; body = "" }
  }
}

function New-AccessToken([string]$role = "USER", [int]$uid = 1, [string]$name = "oss_e2e") {
  java -cp scripts/e2e E2eTokenTool access-token --secret $JwtSecret --issuer "meow-server-e2e" --user-id $uid --username $name --role $role --ttl 7200
}
function New-WriteToken([string]$bucket, [string]$key, [int]$ttl = 300) {
  java -cp scripts/e2e E2eTokenTool write-token --private-key e2e/keys/oss-private.pem --issuer meow-oss-e2e --kid e2e-key-1 --bucket $bucket --key $key --ttl $ttl
}
function New-ReadSign([string]$bucket, [string]$key, [int64]$expires) {
  java -cp scripts/e2e E2eTokenTool read-sign --secret $StorageTokenSecret --bucket $bucket --key $key --expires $expires
}
function Sha256Hex([byte[]]$b) {
  $sha = [System.Security.Cryptography.SHA256]::Create()
  ($sha.ComputeHash($b) | ForEach-Object { $_.ToString("x2") }) -join ""
}
function Percentile([double[]]$arr,[double]$p) {
  if ($arr.Count -eq 0) { return 0 }
  $s = $arr | Sort-Object
  $idx = [Math]::Min($s.Count - 1, [Math]::Floor(($s.Count - 1) * $p))
  return [double]$s[$idx]
}

$token = New-AccessToken "USER" 1 "oss_e2e"
$admin = New-AccessToken "ADMIN" 2 "oss_admin"

function Merge-WorkerResults($workerResults) {
  foreach ($r in $workerResults) {
    foreach ($m in $r.metrics) { $script:items += $m }
    $script:uploaded += [int64]$r.uploaded
    $script:downloaded += [int64]$r.downloaded
  }
}

function Run-SmallObjectMixed {
  $wr = 1..$Concurrency | ForEach-Object -Parallel {
    $requestsPerWorker = $using:RequestsPerWorker
    $fileSizeKb = $using:FileSizeKb
    $baseUrl = $using:BaseUrl
    $tokenLocal = $using:token
    $worker = $_
    $metrics = @()
    $uploaded = 0L
    $downloaded = 0L
    for ($i = 1; $i -le $requestsPerWorker; $i++) {
      $key = "e2e/stress/small-$worker-$i.bin"
      $bytes = New-Object byte[] ($fileSizeKb * 1024)
      (New-Object Random ($worker * 1000 + $i)).NextBytes($bytes)
      $wt = java -cp scripts/e2e E2eTokenTool write-token --private-key e2e/keys/oss-private.pem --issuer meow-oss-e2e --kid e2e-key-1 --bucket public --key $key --ttl 300
      $h = @{ "Authorization" = "Bearer $tokenLocal"; "X-Write-Token" = $wt }

      $t0 = Get-Date
      try { $r = Invoke-WebRequest -Uri "$baseUrl/file/public/$key" -Method Put -Headers $h -Body $bytes -UseBasicParsing -TimeoutSec 30 -ErrorAction Stop; $st = [int]$r.StatusCode; $len = [int64]$r.RawContentLength } catch { $st = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode.value__ } else { 0 }; $len = 0 }
      $metrics += [pscustomobject]@{ lat = (New-TimeSpan $t0 (Get-Date)).TotalMilliseconds; status = $st; bytes = $len }
      $uploaded += $bytes.Length

      foreach ($req in @(
          @{ u = "$baseUrl/file/public/$key?meta=1"; m = "Get"; h = @{} },
          @{ u = "$baseUrl/file/public/$key"; m = "Get"; h = @{ "Range" = "bytes=0-1023" } },
          @{ u = "$baseUrl/file/public/$key"; m = "Get"; h = @{} },
          @{ u = "$baseUrl/file/public/$key"; m = "Delete"; h = $h }
        )) {
        $t = Get-Date
        try { $x = Invoke-WebRequest -Uri $req.u -Method $req.m -Headers $req.h -UseBasicParsing -TimeoutSec 30 -ErrorAction Stop; $xs = [int]$x.StatusCode; $xl = [int64]$x.RawContentLength } catch { $xs = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode.value__ } else { 0 }; $xl = 0 }
        $metrics += [pscustomobject]@{ lat = (New-TimeSpan $t (Get-Date)).TotalMilliseconds; status = $xs; bytes = $xl }
        if ($req.m -eq "Get" -and $req.h.Count -eq 0 -and -not $req.u.Contains("?meta=1")) { $downloaded += $xl }
      }
    }
    [pscustomobject]@{ metrics = $metrics; uploaded = $uploaded; downloaded = $downloaded }
  } -ThrottleLimit $Concurrency
  Merge-WorkerResults $wr
}

function Run-SameKeyRace {
  $key = "e2e/stress/same-key.txt"
  $wr = 1..$Concurrency | ForEach-Object -Parallel {
    $requestsPerWorker = $using:RequestsPerWorker
    $tokenLocal = $using:token
    $baseUrl = $using:BaseUrl
    $keyLocal = $using:key
    $metrics = @()
    for ($i = 1; $i -le $requestsPerWorker; $i++) {
      $wt = java -cp scripts/e2e E2eTokenTool write-token --private-key e2e/keys/oss-private.pem --issuer meow-oss-e2e --kid e2e-key-1 --bucket public --key $keyLocal --ttl 300
      $h = @{ "Authorization" = "Bearer $tokenLocal"; "X-Write-Token" = $wt }
      $b = [Text.Encoding]::UTF8.GetBytes("same-key-$($_)-$i")
      $t = Get-Date
      try { $r = Invoke-WebRequest -Uri "$baseUrl/file/public/$keyLocal" -Method Put -Headers $h -Body $b -UseBasicParsing -TimeoutSec 30 -ErrorAction Stop; $s = [int]$r.StatusCode } catch { $s = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode.value__ } else { 0 } }
      $metrics += [pscustomobject]@{ lat = (New-TimeSpan $t (Get-Date)).TotalMilliseconds; status = $s; bytes = 0 }
    }
    [pscustomobject]@{ metrics = $metrics; uploaded = 0L; downloaded = 0L }
  } -ThrottleLimit $Concurrency
  Merge-WorkerResults $wr
  $meta = Invoke-Req "Get" "$BaseUrl/file/public/$key?meta=1" @{}
  Add-Metric $meta.lat $meta.status $meta.bytes
}

function Run-DedupeRace {
  $payload = [Text.Encoding]::UTF8.GetBytes("dedupe-race-content")
  $wr = 1..$Concurrency | ForEach-Object -Parallel {
    $requestsPerWorker = $using:RequestsPerWorker
    $tokenLocal = $using:token
    $baseUrl = $using:BaseUrl
    $payloadLocal = $using:payload
    $worker = $_
    $metrics = @()
    for ($i = 1; $i -le $requestsPerWorker; $i++) {
      $k = "e2e/stress/dedupe-$worker-$i.txt"
      $wt = java -cp scripts/e2e E2eTokenTool write-token --private-key e2e/keys/oss-private.pem --issuer meow-oss-e2e --kid e2e-key-1 --bucket public --key $k --ttl 300
      $h = @{ "Authorization" = "Bearer $tokenLocal"; "X-Write-Token" = $wt }
      $t = Get-Date
      try { $r = Invoke-WebRequest -Uri "$baseUrl/file/public/$k" -Method Put -Headers $h -Body $payloadLocal -UseBasicParsing -TimeoutSec 30 -ErrorAction Stop; $s = [int]$r.StatusCode } catch { $s = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode.value__ } else { 0 } }
      $metrics += [pscustomobject]@{ lat = (New-TimeSpan $t (Get-Date)).TotalMilliseconds; status = $s; bytes = 0 }
    }
    [pscustomobject]@{ metrics = $metrics; uploaded = 0L; downloaded = 0L }
  } -ThrottleLimit $Concurrency
  Merge-WorkerResults $wr
}

function Run-Multipart([bool]$ConcurrentParts) {
  $size = $MultipartFileSizeMb * 1024 * 1024
  $partSize = $PartSizeMb * 1024 * 1024
  $bytes = New-Object byte[] $size
  (New-Object Random 42).NextBytes($bytes)
  $hash = Sha256Hex $bytes
  $key = "e2e/stress/multipart-$([guid]::NewGuid().ToString('N')).bin"
  $wt = New-WriteToken "public" $key 900
  $h = @{ "Authorization" = "Bearer $token"; "X-Write-Token" = $wt }
  $init = Invoke-Req "Post" "$BaseUrl/file/public/$key?uploads=1&totalSize=$size&fileHash=$hash" $h
  Add-Metric $init.lat $init.status $init.bytes
  if ($init.status -ne 200) { return }
  $uploadId = (($init.body | ConvertFrom-Json).data.uploadId)
  $partCount = [int][Math]::Ceiling($size / $partSize)

  if ($ConcurrentParts) {
    $results = 1..$partCount | ForEach-Object -Parallel {
      $partSizeLocal = $using:partSize
      $sizeLocal = $using:size
      $allBytes = $using:bytes
      $baseUrl = $using:BaseUrl
      $keyLocal = $using:key
      $uploadIdLocal = $using:uploadId
      $headersLocal = $using:h
      $p = $_
      $st = ($p - 1) * $partSizeLocal
      $ed = [Math]::Min($sizeLocal - 1, $st + $partSizeLocal - 1)
      $part = $allBytes[$st..$ed]
      $t = Get-Date
      try { $r = Invoke-WebRequest -Uri "$baseUrl/file/public/$keyLocal?uploadId=$uploadIdLocal&partNumber=$p" -Method Put -Headers $headersLocal -Body $part -UseBasicParsing -TimeoutSec 60 -ErrorAction Stop; $s = [int]$r.StatusCode; $l = [int64]$r.RawContentLength } catch { $s = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode.value__ } else { 0 }; $l = 0 }
      [pscustomobject]@{ lat = (New-TimeSpan $t (Get-Date)).TotalMilliseconds; status = $s; bytes = $l; uploaded = $part.Length }
    } -ThrottleLimit ([Math]::Min($partCount, $Concurrency))
    foreach ($x in $results) { Add-Metric $x.lat $x.status $x.bytes; $script:uploaded += [int64]$x.uploaded }
  } else {
    for ($p = 1; $p -le $partCount; $p++) {
      $st = ($p - 1) * $partSize
      $ed = [Math]::Min($size - 1, $st + $partSize - 1)
      $part = $bytes[$st..$ed]
      $r = Invoke-Req "Put" "$BaseUrl/file/public/$key?uploadId=$uploadId&partNumber=$p" $h $part
      Add-Metric $r.lat $r.status $r.bytes
      $script:uploaded += [int64]$part.Length
    }
  }
  $complete = Invoke-Req "Post" "$BaseUrl/file/public/$key?uploadId=$uploadId&complete=1" $h
  Add-Metric $complete.lat $complete.status $complete.bytes
  $range = Invoke-Req "Get" "$BaseUrl/file/public/$key" @{ "Range" = "bytes=1024-65535" }
  Add-Metric $range.lat $range.status $range.bytes
  $full = Invoke-Req "Get" "$BaseUrl/file/public/$key" @{}
  Add-Metric $full.lat $full.status $full.bytes
  $script:downloaded += [int64]$full.bytes
}

function Run-RangeReadHeavy {
  $size = [Math]::Max($MultipartFileSizeMb, 8) * 1024 * 1024
  $key = "e2e/stress/range-heavy.bin"
  $bytes = New-Object byte[] $size
  (New-Object Random 11).NextBytes($bytes)
  $wt = New-WriteToken "public" $key 300
  $h = @{ "Authorization" = "Bearer $token"; "X-Write-Token" = $wt }
  $up = Invoke-Req "Put" "$BaseUrl/file/public/$key" $h $bytes
  Add-Metric $up.lat $up.status $up.bytes

  $wr = 1..$Concurrency | ForEach-Object -Parallel {
    $requestsPerWorker = $using:RequestsPerWorker
    $sizeLocal = $using:size
    $baseUrl = $using:BaseUrl
    $keyLocal = $using:key
    $metrics = @()
    $downloaded = 0L
    $rnd = New-Object Random ($_ * 997)
    for ($i = 1; $i -le $requestsPerWorker; $i++) {
      $start = $rnd.Next(0, $sizeLocal - 4096)
      $end = [Math]::Min($sizeLocal - 1, $start + $rnd.Next(512, 65536))
      $t = Get-Date
      try { $r = Invoke-WebRequest -Uri "$baseUrl/file/public/$keyLocal" -Method Get -Headers @{ "Range" = "bytes=$start-$end" } -UseBasicParsing -TimeoutSec 30 -ErrorAction Stop; $s = [int]$r.StatusCode; $len = [int64]$r.RawContentLength } catch { $s = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode.value__ } else { 0 }; $len = 0 }
      $isExpectedReject = ($i % 5 -eq 0)
      $metrics += [pscustomobject]@{ lat = (New-TimeSpan $t (Get-Date)).TotalMilliseconds; status = $s; bytes = $len; expectedReject = $isExpectedReject }
      $downloaded += $len
    }
    [pscustomobject]@{ metrics = $metrics; uploaded = 0L; downloaded = $downloaded }
  } -ThrottleLimit $Concurrency
  Merge-WorkerResults $wr
}

function Run-PrivateReadSignHeavy {
  $key = "e2e/stress/private-heavy.txt"
  $wt = New-WriteToken "private" $key 300
  $h = @{ "Authorization" = "Bearer $token"; "X-Write-Token" = $wt }
  $up = Invoke-Req "Put" "$BaseUrl/file/private/$key" $h ([Text.Encoding]::UTF8.GetBytes("private-heavy-content"))
  Add-Metric $up.lat $up.status $up.bytes

  $wr = 1..$Concurrency | ForEach-Object -Parallel {
    $requestsPerWorker = $using:RequestsPerWorker
    $secretLocal = $using:StorageTokenSecret
    $baseUrl = $using:BaseUrl
    $keyLocal = $using:key
    $metrics = @()
    for ($i = 1; $i -le $requestsPerWorker; $i++) {
      $exp = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds() + 300
      $sign = java -cp scripts/e2e E2eTokenTool read-sign --secret $secretLocal --bucket private --key $keyLocal --expires $exp
      $url = if ($i % 5 -eq 0) { "$baseUrl/file/private/$keyLocal?expires=$($exp + 1)&sign=$sign" } else { "$baseUrl/file/private/$keyLocal?expires=$exp&sign=$sign" }
      $t = Get-Date
      try { $r = Invoke-WebRequest -Uri $url -Method Get -UseBasicParsing -TimeoutSec 30 -ErrorAction Stop; $s = [int]$r.StatusCode; $len = [int64]$r.RawContentLength } catch { $s = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode.value__ } else { 0 }; $len = 0 }
      $metrics += [pscustomobject]@{ lat = (New-TimeSpan $t (Get-Date)).TotalMilliseconds; status = $s; bytes = $len }
    }
    [pscustomobject]@{ metrics = $metrics; uploaded = 0L; downloaded = 0L }
  } -ThrottleLimit $Concurrency
  Merge-WorkerResults $wr
}

function Run-GcWithResidue {
  $key = "e2e/stress/gc-residue.bin"
  $wt = New-WriteToken "public" $key 300
  $h = @{ "Authorization" = "Bearer $token"; "X-Write-Token" = $wt }
  $size = 2 * 1024 * 1024
  $payload = New-Object byte[] $size
  (New-Object Random 9).NextBytes($payload)
  $hash = Sha256Hex $payload
  $init = Invoke-Req "Post" "$BaseUrl/file/public/$key?uploads=1&totalSize=$size&fileHash=$hash" $h
  Add-Metric $init.lat $init.status $init.bytes
  if ($init.status -ne 200) { return }
  $id = (($init.body | ConvertFrom-Json).data.uploadId)
  $part = $payload[0..(1024*1024-1)]
  $p1 = Invoke-Req "Put" "$BaseUrl/file/public/$key?uploadId=$id&partNumber=1" $h $part
  Add-Metric $p1.lat $p1.status $p1.bytes

  $env:PGPASSWORD = $PgPassword
  psql -h $PgHost -p $PgPort -U $PgUser -d meow_storage_e2e -v ON_ERROR_STOP=1 -c "UPDATE multipart_upload SET expires_at = NOW() - INTERVAL '10 minutes' WHERE upload_id = '$id';" | Out-Null
  Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue

  $gc = Invoke-Req "Post" "$BaseUrl/api/storage/admin/gc" @{ "Authorization" = "Bearer $admin" }
  Add-Metric $gc.lat $gc.status $gc.bytes
}

switch ($Workload) {
  "small-object-mixed" { Run-SmallObjectMixed }
  "same-key-race" { Run-SameKeyRace }
  "dedupe-race" { Run-DedupeRace }
  "multipart-heavy" { Run-Multipart $false }
  "multipart-concurrent-parts" { Run-Multipart $true }
  "range-read-heavy" { Run-RangeReadHeavy }
  "private-read-sign-heavy" { Run-PrivateReadSignHeavy }
  "gc-with-residue" { Run-GcWithResidue }
  default {
    Run-SmallObjectMixed
    Run-SameKeyRace
    Run-DedupeRace
    Run-Multipart $false
    Run-Multipart $true
    Run-RangeReadHeavy
    Run-PrivateReadSignHeavy
    Run-GcWithResidue
  }
}

$lat = @($script:items | ForEach-Object { $_.lat })
$total = $script:items.Count
$success = @($script:items | Where-Object { $_.status -ge 200 -and $_.status -lt 400 }).Count
$dist = @{}
$script:items | ForEach-Object {
  $k = [string]$_.status
  if (-not $dist.ContainsKey($k)) { $dist[$k] = 0 }
  $dist[$k]++
}
$finished = Get-Date
$avg = if ($total -gt 0) { ($lat | Measure-Object -Average).Average } else { 0.0 }
$expectedRejects = @($script:items | Where-Object { $_.expectedReject -eq $true -and $_.status -eq 401 }).Count
$unexpectedFailed = [Math]::Max(0, ($total - $success - $expectedRejects))

$report = [pscustomobject]@{
  workload = $Workload
  totalRequests = $total
  success = $success
  failed = ($total - $success)
  expectedRejects = $expectedRejects
  unexpectedFailed = $unexpectedFailed
  statusCodeDistribution = $dist
  avgMs = [math]::Round($avg, 2)
  p50Ms = [math]::Round((Percentile $lat 0.5), 2)
  p95Ms = [math]::Round((Percentile $lat 0.95), 2)
  p99Ms = [math]::Round((Percentile $lat 0.99), 2)
  throughputReqPerSec = [math]::Round(($total / [Math]::Max(1, (New-TimeSpan $started $finished).TotalSeconds)), 2)
  totalBytesUploaded = $script:uploaded
  totalBytesDownloaded = $script:downloaded
  startedAt = $started.ToString("s")
  finishedAt = $finished.ToString("s")
  parameters = @{
    workload = $Workload
    concurrency = $Concurrency
    requestsPerWorker = $RequestsPerWorker
    fileSizeKb = $FileSizeKb
    multipartFileSizeMb = $MultipartFileSizeMb
    partSizeMb = $PartSizeMb
    durationSeconds = $DurationSeconds
  }
}

$report | ConvertTo-Json -Depth 8 | Set-Content "target/e2e-reports/stress-report.json" -Encoding UTF8
@(
  "workload=$($report.workload)"
  "totalRequests=$($report.totalRequests) success=$($report.success) failed=$($report.failed)"
  "avgMs=$($report.avgMs) p50Ms=$($report.p50Ms) p95Ms=$($report.p95Ms) p99Ms=$($report.p99Ms)"
  "throughputReqPerSec=$($report.throughputReqPerSec)"
  "statusCodeDistribution=$($report.statusCodeDistribution | ConvertTo-Json -Compress)"
  "parameters=$($report.parameters | ConvertTo-Json -Compress)"
) | Set-Content "target/e2e-reports/stress-report.txt" -Encoding UTF8

Write-Host "Stress done: $Workload"
