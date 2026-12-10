$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $PSScriptRoot ".env"
if (Test-Path $envFile) {
  Get-Content $envFile | ForEach-Object {
    if ($_ -match '^\s*#' -or $_ -match '^\s*$') { return }
    $pair = $_ -split '=', 2
    [Environment]::SetEnvironmentVariable($pair[0], $pair[1], "Process")
  }
}
foreach ($name in @("DB_URL","DB_USERNAME","DB_PASSWORD","JWT_SECRET","FIELD_KEY","HASH_KEY","BACKUP_KEY")) {
  if (-not [Environment]::GetEnvironmentVariable($name, "Process")) {
    throw "请设置 $name"
  }
}
$env:TZ = "Asia/Shanghai"
$jar = Join-Path $root "backend\target\cardiology-bed.jar"
if (-not (Test-Path $jar)) {
  Push-Location (Join-Path $root "backend")
  mvn -q -DskipTests package
  Pop-Location
}
java -jar $jar
