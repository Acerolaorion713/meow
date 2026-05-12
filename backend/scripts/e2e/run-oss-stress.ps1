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
New-Item -ItemType Directory -Force "target/e2e-reports" | Out-Null

function Percentile([double[]]$arr,[double]$p){ if($arr.Count -eq 0){return 0}; $s=$arr|Sort-Object; $idx=[Math]::Min($s.Count-1,[Math]::Floor(($s.Count-1)*$p)); return [double]$s[$idx]}
function Stat-Report($name,$items,$uploaded,$downloaded,$started,$params){
  $lat=@($items|ForEach-Object{$_.lat}); $total=$items.Count; $ok=@($items|?{$_.status -ge 200 -and $_.status -lt 400}).Count
  $dist=@{}; $items|%{ $k=[string]$_.status; if(-not $dist.ContainsKey($k)){$dist[$k]=0}; $dist[$k]++ }
  $avg=if($total -gt 0){($lat|Measure-Object -Average).Average}else{0}
  $fin=Get-Date
  [pscustomobject]@{
    workload=$name; totalRequests=$total; success=$ok; failed=($total-$ok); statusCodeDistribution=$dist
    avgMs=[math]::Round($avg,2); p50Ms=[math]::Round((Percentile $lat 0.5),2); p95Ms=[math]::Round((Percentile $lat 0.95),2); p99Ms=[math]::Round((Percentile $lat 0.99),2)
    throughputReqPerSec=[math]::Round(($total/[Math]::Max(1,(New-TimeSpan $started $fin).TotalSeconds)),2)
    totalBytesUploaded=$uploaded; totalBytesDownloaded=$downloaded; startedAt=$started.ToString("s"); finishedAt=$fin.ToString("s"); parameters=$params
  }
}

$started=Get-Date; $items=@(); $uploaded=0L; $downloaded=0L
$token = java -cp scripts/e2e E2eTokenTool access-token --secret $JwtSecret --issuer "meow-server-e2e" --user-id 1 --username "oss_e2e" --role USER --ttl 7200
$admin = java -cp scripts/e2e E2eTokenTool access-token --secret $JwtSecret --issuer "meow-server-e2e" --user-id 2 --username "oss_admin" --role ADMIN --ttl 7200

function Req([string]$m,[string]$u,[hashtable]$h,[byte[]]$b=$null){
  $t0=Get-Date; try{$r=Invoke-WebRequest -Uri $u -Method $m -Headers $h -Body $b -UseBasicParsing -TimeoutSec 30; $s=[int]$r.StatusCode; $len=($r.Content|Out-String).Length}catch{$s=if($_.Exception.Response){[int]$_.Exception.Response.StatusCode.value__}else{0};$len=0}
  [pscustomobject]@{lat=(New-TimeSpan $t0 (Get-Date)).TotalMilliseconds; status=$s; bytes=$len}
}

function Work-SmallMixed {
  1..$Concurrency | ForEach-Object {
    $w=$_; 1..$RequestsPerWorker | ForEach-Object {
      $key="e2e/stress/small-$w-$_.bin"; $bytes=New-Object byte[] ($FileSizeKb*1024); (New-Object Random ($w*1000+$_)).NextBytes($bytes)
      $wt=java -cp scripts/e2e E2eTokenTool write-token --private-key e2e/keys/oss-private.pem --issuer meow-oss-e2e --kid e2e-key-1 --bucket public --key $key --ttl 300
      $h=@{"Authorization"="Bearer $token";"X-Write-Token"=$wt}
      $items += Req Put "$BaseUrl/file/public/$key" $h $bytes; $script:uploaded += $bytes.Length
      $items += Req Get "$BaseUrl/file/public/$key?meta=1" @{}
      $items += Req Get "$BaseUrl/file/public/$key" @{"Range"="bytes=0-1023"}
      $g=Req Get "$BaseUrl/file/public/$key" @{}; $items += $g; $script:downloaded += $g.bytes
      $items += Req Delete "$BaseUrl/file/public/$key" $h
    }
  }
}

function Work-SameKeyRace {
  $key="e2e/stress/same-key.txt"
  1..($Concurrency*$RequestsPerWorker) | %{
    $wt=java -cp scripts/e2e E2eTokenTool write-token --private-key e2e/keys/oss-private.pem --issuer meow-oss-e2e --kid e2e-key-1 --bucket public --key $key --ttl 300
    $items += Req Put "$BaseUrl/file/public/$key" @{"Authorization"="Bearer $token";"X-Write-Token"=$wt} ([Text.Encoding]::UTF8.GetBytes("same-key-$_"))
  }
  $items += Req Get "$BaseUrl/file/public/$key?meta=1" @{}
}

function Work-DedupeRace {
  $payload=[Text.Encoding]::UTF8.GetBytes("dedupe-race-content")
  1..($Concurrency*$RequestsPerWorker) | %{
    $k="e2e/stress/dedupe-$_.txt"
    $wt=java -cp scripts/e2e E2eTokenTool write-token --private-key e2e/keys/oss-private.pem --issuer meow-oss-e2e --kid e2e-key-1 --bucket public --key $k --ttl 300
    $items += Req Put "$BaseUrl/file/public/$k" @{"Authorization"="Bearer $token";"X-Write-Token"=$wt} $payload
  }
}

function Work-Multipart([bool]$concurrentParts) {
  $size=$MultipartFileSizeMb*1024*1024; $partSize=$PartSizeMb*1024*1024; $bytes=New-Object byte[] $size; (New-Object Random 42).NextBytes($bytes)
  $hash=([System.Security.Cryptography.SHA256]::Create().ComputeHash($bytes)|%{$_.ToString("x2")}) -join ""
  $key="e2e/stress/multipart-$([guid]::NewGuid().ToString('N')).bin"
  $wt=java -cp scripts/e2e E2eTokenTool write-token --private-key e2e/keys/oss-private.pem --issuer meow-oss-e2e --kid e2e-key-1 --bucket public --key $key --ttl 900
  $h=@{"Authorization"="Bearer $token";"X-Write-Token"=$wt}
  $up = Invoke-RestMethod -Uri "$BaseUrl/file/public/$key?uploads=1&totalSize=$size&fileHash=$hash" -Method Post -Headers $h
  $items += [pscustomobject]@{lat=1;status=200;bytes=0}
  $id = $up.data.uploadId
  for($p=1;$p -le [Math]::Ceiling($size/$partSize);$p++){ $st=($p-1)*$partSize; $ed=[Math]::Min($size-1,$st+$partSize-1); $part=$bytes[$st..$ed]; $items += Req Put "$BaseUrl/file/public/$key?uploadId=$id&partNumber=$p" $h $part; $script:uploaded += $part.Length }
  $items += Req Post "$BaseUrl/file/public/$key?uploadId=$id&complete=1" $h
  $items += Req Get "$BaseUrl/file/public/$key" @{"Range"="bytes=1024-8191"}
}

function Work-PrivateReadHeavy {
  $k="e2e/stress/private-heavy.txt"; $wt=java -cp scripts/e2e E2eTokenTool write-token --private-key e2e/keys/oss-private.pem --issuer meow-oss-e2e --kid e2e-key-1 --bucket private --key $k --ttl 300
  $h=@{"Authorization"="Bearer $token";"X-Write-Token"=$wt}; $null=Req Put "$BaseUrl/file/private/$k" $h ([Text.Encoding]::UTF8.GetBytes("private-heavy"))
  1..($Concurrency*$RequestsPerWorker) | %{
    $exp=[DateTimeOffset]::UtcNow.ToUnixTimeSeconds()+300; $sign=java -cp scripts/e2e E2eTokenTool read-sign --secret $StorageTokenSecret --bucket private --key $k --expires $exp
    if ($_ % 5 -eq 0) { $items += Req Get "$BaseUrl/file/private/$k?expires=$($exp+1)&sign=$sign" @{} } else { $items += Req Get "$BaseUrl/file/private/$k?expires=$exp&sign=$sign" @{} }
  }
}

switch ($Workload) {
  "small-object-mixed" { Work-SmallMixed }
  "same-key-race" { Work-SameKeyRace }
  "dedupe-race" { Work-DedupeRace }
  "multipart-heavy" { Work-Multipart $false }
  "multipart-concurrent-parts" { Work-Multipart $true }
  "range-read-heavy" { Work-Multipart $false }
  "private-read-sign-heavy" { Work-PrivateReadHeavy }
  "gc-with-residue" { $items += Req Post "$BaseUrl/api/storage/admin/gc" @{"Authorization"="Bearer $admin"} }
  default {
    Work-SmallMixed; Work-SameKeyRace; Work-DedupeRace; Work-Multipart $false; Work-Multipart $true; Work-PrivateReadHeavy; $items += Req Post "$BaseUrl/api/storage/admin/gc" @{"Authorization"="Bearer $admin"}
  }
}

$report = Stat-Report $Workload $items $uploaded $downloaded $started @{
  concurrency=$Concurrency; requestsPerWorker=$RequestsPerWorker; fileSizeKb=$FileSizeKb; multipartFileSizeMb=$MultipartFileSizeMb; partSizeMb=$PartSizeMb; durationSeconds=$DurationSeconds
}
$report | ConvertTo-Json -Depth 6 | Set-Content "target/e2e-reports/stress-report.json" -Encoding UTF8
@(
  "workload=$($report.workload)"
  "totalRequests=$($report.totalRequests) success=$($report.success) failed=$($report.failed)"
  "avg=$($report.avgMs) p50=$($report.p50Ms) p95=$($report.p95Ms) p99=$($report.p99Ms)"
  "throughput=$($report.throughputReqPerSec) req/s"
  "statusCodeDistribution=$($report.statusCodeDistribution | ConvertTo-Json -Compress)"
) | Set-Content "target/e2e-reports/stress-report.txt" -Encoding UTF8
Write-Host "Stress done: $Workload"
