$out = if ($args.Count -gt 0) { $args[0] } else { Join-Path $PSScriptRoot ".env" }
function New-Secret([int]$bytes) {
  $buffer = New-Object byte[] $bytes
  [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($buffer)
  return [Convert]::ToBase64String($buffer)
}
@"
MYSQL_ROOT_PASSWORD=$(New-Secret 24)
DB_USERNAME=bed_app
DB_PASSWORD=$(New-Secret 24)
JWT_SECRET=$(New-Secret 48)
FIELD_KEY=$(New-Secret 32)
HASH_KEY=$(New-Secret 32)
BACKUP_KEY=$(New-Secret 32)
ADMIN_USERNAME=bedadmin
ADMIN_PASSWORD=
BACKUP_DIR=./data/backups
CORS_ORIGINS=http://127.0.0.1:5173,http://localhost:8088
WEB_PORT=8088
APP_SWAGGER_ENABLED=true
DEMO_ENABLED=false
"@ | Set-Content -Path $out -Encoding ascii
Write-Host ("已写入 " + $out + "。请编辑 ADMIN_PASSWORD 后再启动。口令需含大写、小写和数字，至少 8 位。")
