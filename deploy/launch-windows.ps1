$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
New-Item -ItemType Directory -Force -Path (Join-Path $root "data") | Out-Null
$env:SERVER_ADDRESS = "0.0.0.0"
$env:SERVER_PORT = "8080"
$env:BED_WEB_HOST = "0.0.0.0"
$env:BED_WEB_PORT = "5173"
$env:TZ = "Asia/Shanghai"
if (-not $env:CORS_ORIGINS) {
  $env:CORS_ORIGINS = "http://127.0.0.1:5173,http://localhost:5173"
}
$api = Start-Process -FilePath "java" -ArgumentList @(
  "-jar", "backend\target\cardiology-bed.jar",
  "--server.address=0.0.0.0",
  "--server.port=8080"
) -WorkingDirectory $root -PassThru
Set-Content -Path (Join-Path $root "data\bed-api.pid") -Value $api.Id -Encoding ascii
$npm = (Get-Command npm.cmd -ErrorAction SilentlyContinue).Source
if (-not $npm) { $npm = (Get-Command npm).Source }
$web = Start-Process -FilePath $npm -ArgumentList @(
  "run", "dev", "--", "--host", "0.0.0.0", "--port", "5173"
) -WorkingDirectory (Join-Path $root "frontend") -PassThru
Set-Content -Path (Join-Path $root "data\bed-web.pid") -Value $web.Id -Encoding ascii
Write-Host "后端进程 $($api.Id) 监听 0.0.0.0:8080"
Write-Host "页面进程 $($web.Id) 监听 0.0.0.0:5173"
