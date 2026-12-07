@echo off
setlocal EnableExtensions
cd /d "%~dp0"
chcp 65001 >nul

set "PORT=3000"
if exist ".env" (
  for /f "usebackq eol=# tokens=1,* delims==" %%A in (".env") do (
    if /i "%%A"=="PORT" set "PORT=%%B"
  )
)
for /f "tokens=* delims= " %%P in ("%PORT%") do set "PORT=%%P"

echo 正在停止监听 %PORT% 端口的进程...
set "STOPPED="
for /f "tokens=5" %%P in ('netstat -ano ^| findstr /r /c:":%PORT%[^0-9].*LISTENING"') do (
  echo 结束进程 %%P
  taskkill /PID %%P /F
  set "STOPPED=1"
)
if not defined STOPPED echo 没有发现正在监听 %PORT% 的进程。
echo 完成。
pause
exit /b 0
