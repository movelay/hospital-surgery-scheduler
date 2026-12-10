$ErrorActionPreference = "Stop"
$envFile = Join-Path $PSScriptRoot ".env"
if (-not (Test-Path $envFile)) {
  & (Join-Path $PSScriptRoot "gen-env.ps1")
}
function New-Secret([int]$bytes) {
  $buffer = New-Object byte[] $bytes
  [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($buffer)
  return [Convert]::ToBase64String($buffer)
}
function New-AdminPassword {
  $alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
  $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
  $buf = New-Object byte[] 16
  $rng.GetBytes($buf)
  $chars = New-Object char[] 16
  for ($i = 0; $i -lt 16; $i++) {
    $chars[$i] = $alphabet[$buf[$i] % $alphabet.Length]
  }
  $pwd = -join $chars
  if ($pwd -cnotmatch "[A-Z]") { $pwd = "A" + $pwd.Substring(1) }
  if ($pwd -cnotmatch "[a-z]") { $pwd = $pwd.Substring(0, 1) + "b" + $pwd.Substring(2) }
  if ($pwd -notmatch "[0-9]") { $pwd = $pwd.Substring(0, $pwd.Length - 1) + "7" }
  return $pwd
}
$lines = @(Get-Content -Path $envFile)
$map = [ordered]@{}
$order = New-Object System.Collections.Generic.List[string]
foreach ($line in $lines) {
  if ($line -match '^\s*#' -or $line -match '^\s*$') { continue }
  $pair = $line -split '=', 2
  $key = $pair[0].Trim()
  $value = ""
  if ($pair.Count -gt 1) { $value = $pair[1] }
  if (-not $map.Contains($key)) { $order.Add($key) }
  $map[$key] = $value
}
function Ensure-Key([string]$key, [string]$value) {
  if (-not $map.Contains($key)) { $order.Add($key) }
  if (-not $map.Contains($key) -or [string]::IsNullOrWhiteSpace([string]$map[$key])) {
    $map[$key] = $value
    return $true
  }
  return $false
}
Ensure-Key "DB_USERNAME" "bed_app" | Out-Null
Ensure-Key "DB_PASSWORD" (New-Secret 24) | Out-Null
Ensure-Key "JWT_SECRET" (New-Secret 48) | Out-Null
Ensure-Key "FIELD_KEY" (New-Secret 32) | Out-Null
Ensure-Key "HASH_KEY" (New-Secret 32) | Out-Null
Ensure-Key "BACKUP_KEY" (New-Secret 32) | Out-Null
Ensure-Key "ADMIN_USERNAME" "bedadmin" | Out-Null
$madePassword = Ensure-Key "ADMIN_PASSWORD" (New-AdminPassword)
$defaultUrl = "jdbc:mysql://127.0.0.1:3306/cardiology_bed?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&connectionTimeZone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false"
Ensure-Key "DB_URL" $defaultUrl | Out-Null
Ensure-Key "BACKUP_DIR" "./data/backups" | Out-Null
Ensure-Key "APP_SWAGGER_ENABLED" "true" | Out-Null
Ensure-Key "DEMO_ENABLED" "false" | Out-Null
$out = New-Object System.Collections.Generic.List[string]
foreach ($key in $order) {
  $out.Add("$key=$($map[$key])")
}
$utf8 = New-Object System.Text.UTF8Encoding $false
[System.IO.File]::WriteAllLines($envFile, $out, $utf8)
if ($madePassword) {
  Write-Host "已把初始管理员口令写入 deploy\.env 的 ADMIN_PASSWORD。请用记事本查看，登录后立即修改。"
} else {
  Write-Host "deploy\.env 已就绪。"
}
Write-Host "请确认本机 MySQL 已启动，并且 DB_URL 中的账号可以登录数据库 cardiology_bed。"
