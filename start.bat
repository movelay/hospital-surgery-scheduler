@echo off
setlocal EnableExtensions
cd /d "%~dp0"
chcp 65001 >nul

echo =========================================
echo   医院手术排班管理系统
echo =========================================
echo 正在检查本机环境。服务会监听 0.0.0.0。
echo.

where node >nul 2>&1
if errorlevel 1 (
  echo 未找到 Node.js。请先安装 Node.js，然后重新双击本文件。
  pause
  exit /b 1
)
where npm >nul 2>&1
if errorlevel 1 (
  echo 未找到 npm。请重新安装 Node.js，并确认安装时勾选了 npm。
  pause
  exit /b 1
)

if not exist ".env" (
  if exist ".env.example" (
    copy /y ".env.example" ".env" >nul
    echo 已根据 .env.example 生成 .env。
  )
)

set "PORT=3000"
if exist ".env" (
  for /f "usebackq eol=# tokens=1,* delims==" %%A in (".env") do (
    if /i "%%A"=="PORT" set "PORT=%%B"
  )
)
for /f "tokens=* delims= " %%P in ("%PORT%") do set "PORT=%%P"

if not exist "node_modules\" (
  echo 正在安装根目录依赖...
  call npm install
  if errorlevel 1 (
    echo 根目录依赖安装失败。
    pause
    exit /b 1
  )
)

if not exist "client\node_modules\" (
  echo 正在安装前端依赖...
  pushd client
  call npm install
  if errorlevel 1 (
    popd
    echo 前端依赖安装失败。
    pause
    exit /b 1
  )
  popd
)

if not exist "client\build\index.html" (
  echo 正在构建前端...
  pushd client
  call npm run build
  if errorlevel 1 (
    popd
    echo 前端构建失败。
    pause
    exit /b 1
  )
  popd
)

if not exist "data\" mkdir data

echo.
echo 监听地址: 0.0.0.0:%PORT%
echo 本机访问: http://127.0.0.1:%PORT%
echo 局域网访问:
set "FOUND_LAN="
for /f "tokens=2 delims=:" %%I in ('ipconfig ^| findstr /i "IPv4"') do call :showlan %%I
if not defined FOUND_LAN echo   未发现内网 IPv4，请只使用本机地址。
echo.
echo 保持本窗口打开。按 Ctrl+C 停止，或双击 stop.bat。
echo =========================================
echo.

set "NODE_ENV=production"
set "HOST=0.0.0.0"
set "PORT=%PORT%"
call npm start
echo.
echo 服务已停止。
pause
exit /b 0

:showlan
set "IP=%*"
set "IP=%IP: =%"
if "%IP%"=="" exit /b 0
echo %IP% | findstr /b /c:"127." >nul
if not errorlevel 1 exit /b 0
echo   http://%IP%:%PORT%
set "FOUND_LAN=1"
exit /b 0
