@echo off
cd /d "%~dp0"
chcp 65001 >nul
echo 心血管内科住院床位预约
echo.

where powershell >nul 2>&1
if errorlevel 1 (
  echo 未找到 PowerShell。
  pause
  exit /b 1
)
where java >nul 2>&1
if errorlevel 1 (
  echo 未找到 Java。请安装 JDK 21，然后重新打开资源管理器再双击。
  pause
  exit /b 1
)
where node >nul 2>&1
if errorlevel 1 (
  echo 未找到 Node.js。请安装 Node.js 22，并保留 npm。
  pause
  exit /b 1
)
where npm >nul 2>&1
if errorlevel 1 (
  echo 未找到 npm。
  pause
  exit /b 1
)

echo 正在检查 deploy\.env
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0deploy\prepare-windows-env.ps1"
if errorlevel 1 (
  echo 准备 deploy\.env 失败。
  pause
  exit /b 1
)

for /f "usebackq eol=# tokens=1,* delims==" %%A in ("%~dp0deploy\.env") do (
  if not "%%A"=="" set "%%A=%%B"
)
if "%ADMIN_PASSWORD%"=="" (
  echo ADMIN_PASSWORD 仍为空。请编辑 deploy\.env 后重新双击。
  pause
  exit /b 1
)
if "%DB_URL%"=="" (
  echo DB_URL 仍为空。请编辑 deploy\.env 后重新双击。
  pause
  exit /b 1
)

set "SERVER_ADDRESS=0.0.0.0"
set "SERVER_PORT=8080"
set "BED_WEB_HOST=0.0.0.0"
set "BED_WEB_PORT=5173"
set "TZ=Asia/Shanghai"
set "CORS_ORIGINS=http://127.0.0.1:5173,http://localhost:5173"
for /f "tokens=2 delims=:" %%I in ('ipconfig ^| findstr /i "IPv4"') do (
  call :addcors %%I
)

if not exist "%~dp0data\backups" mkdir "%~dp0data\backups"

netstat -ano | findstr /r /c:":8080[^0-9].*LISTENING" >nul
if not errorlevel 1 (
  echo 端口 8080 已在监听。请先双击 stop.bat。
  pause
  exit /b 1
)
netstat -ano | findstr /r /c:":5173[^0-9].*LISTENING" >nul
if not errorlevel 1 (
  echo 端口 5173 已在监听。请先双击 stop.bat。
  pause
  exit /b 1
)

if not exist "%~dp0backend\target\cardiology-bed.jar" (
  where mvn >nul 2>&1
  if errorlevel 1 (
    echo 未找到 Maven，且后端 jar 不存在。
    pause
    exit /b 1
  )
  echo 正在构建后端，首次会比较久。
  pushd "%~dp0backend"
  call mvn -q -DskipTests package
  if errorlevel 1 (
    echo 后端构建失败。
    popd
    pause
    exit /b 1
  )
  popd
)

if not exist "%~dp0frontend\node_modules" (
  echo 正在安装前端依赖。
  pushd "%~dp0frontend"
  call npm ci
  if errorlevel 1 (
    echo 前端依赖安装失败。
    popd
    pause
    exit /b 1
  )
  popd
)

echo.
echo 监听地址: 0.0.0.0
echo 页面:
echo   本机访问: http://127.0.0.1:5173
echo   局域网访问:
for /f "tokens=2 delims=:" %%I in ('ipconfig ^| findstr /i "IPv4"') do (
  call :showlan %%I 5173
)
echo 接口:
echo   本机访问: http://127.0.0.1:8080
echo   局域网访问:
for /f "tokens=2 delims=:" %%I in ('ipconfig ^| findstr /i "IPv4"') do (
  call :showlan %%I 8080
)
echo.
echo 请用浏览器打开上面的页面地址。
echo 停止请双击 stop.bat。
echo 说明窗口按任意键只会关闭本窗口，服务在另外两个窗口里继续运行。
echo.

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0deploy\launch-windows.ps1"
if errorlevel 1 (
  echo 启动失败。
  pause
  exit /b 1
)
pause
exit /b 0

:addcors
set "IP=%*"
set "IP=%IP: =%"
if "%IP%"=="" exit /b 0
if "%IP:~0,4%"=="127." exit /b 0
if "%IP:~0,8%"=="169.254." exit /b 0
set "CORS_ORIGINS=%CORS_ORIGINS%,http://%IP%:5173"
exit /b 0

:showlan
set "IP=%~1"
set "IP=%IP: =%"
set "SHOWPORT=%~2"
if "%IP%"=="" exit /b 0
if "%IP:~0,4%"=="127." exit /b 0
if "%IP:~0,8%"=="169.254." exit /b 0
echo   http://%IP%:%SHOWPORT%
exit /b 0
