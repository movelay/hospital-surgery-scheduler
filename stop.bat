@echo off
cd /d "%~dp0"
chcp 65001 >nul
echo 正在停止心血管内科床位预约
echo 页面端口 5173，接口端口 8080
if exist "%~dp0data\bed-web.pid" (
  for /f "usebackq" %%P in ("%~dp0data\bed-web.pid") do (
    echo 结束页面进程 %%P
    taskkill /PID %%P /T /F
  )
  del "%~dp0data\bed-web.pid"
)
if exist "%~dp0data\bed-api.pid" (
  for /f "usebackq" %%P in ("%~dp0data\bed-api.pid") do (
    echo 结束接口进程 %%P
    taskkill /PID %%P /T /F
  )
  del "%~dp0data\bed-api.pid"
)
call :killport 5173
call :killport 8080
echo 已停止页面 5173 和接口 8080。
pause
exit /b 0

:killport
for /f "tokens=5" %%P in ('netstat -ano ^| findstr /r /c:":%~1[^0-9].*LISTENING"') do (
  echo 结束监听 %~1 的进程 %%P
  taskkill /PID %%P /F
)
exit /b 0
