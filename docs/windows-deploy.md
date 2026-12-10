# Windows 11 部署说明

本文给医院信息科，说明如何在 Windows 11 上安装并启动心血管内科住院床位预约。日常启动用仓库根目录的 `start.bat`，停止用同目录的 `stop.bat`。

页面端口是 **5173**，接口端口是 **8080**。两个端口都监听 `0.0.0.0`。病区电脑打开页面地址即可，页面会把接口转到本机 8080。

程序目录指放有 `start.bat` 的仓库根目录，例如 `D:\chungwei`。下文把这个目录称为 chungwei。

## 1. 准备的软件

Windows 11 上需要这四样，并且都能在新打开的 cmd 里执行：

| 软件 | 要求 |
| --- | --- |
| JDK | 21。`java -version` 能看到 21 |
| Maven | 能执行 `mvn -version`。首次启动要它来构建后端 |
| Node.js | 22，安装时保留 npm。`node -v` 为 v22，`npm -v` 有版本号 |
| MySQL | 8。服务已启动，只接受本机连接 |

更新代码还需要本机已安装 Git，能在 chungwei 目录执行 `git pull`。

## 2. 安装包位置

四份 Windows 安装包已经放在准备用的 Mac 上，路径是 `/Users/a123/Documents/chungwei/windows-installers`。把下面四个文件原样拷到 Windows 服务器，例如 `D:\installers`，文件名保持不变。

| 文件名 | 用途 |
| --- | --- |
| `OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.msi` | Temurin JDK 21.0.13 |
| `apache-maven-3.9.16-bin.zip` | Apache Maven 3.9.16 |
| `node-v22.23.5-x64.msi` | Node.js 22.23.5 |
| `mysql-8.4.13-winx64.zip` | MySQL 8.4.13 |

## 3. 安装并配置 PATH

每装完一项，关掉已经打开的 cmd 和资源管理器，再重新打开后检查。双击 `start.bat` 时，cmd 用的是资源管理器启动时的 PATH。PATH 改完后若仍提示找不到命令，先注销一次再双击。

### JDK 21

运行 `OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.msi`，安装 Temurin JDK 21.0.13。打开新的 cmd：

```bat
java -version
```

输出里需要有 `21`。若提示找不到 `java`，在「系统属性 → 高级 → 环境变量」中：

1. 新建系统变量 `JAVA_HOME`，值为 JDK 安装目录，例如 `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.1-hotspot`。
2. 在系统变量 `Path` 中增加 `%JAVA_HOME%\bin`。
3. 确定后重新打开 cmd，再执行 `java -version`。

### Maven

把 `apache-maven-3.9.16-bin.zip` 解压到固定目录，例如 `C:\Tools`。解压后的目录是 `C:\Tools\apache-maven-3.9.16`。在系统变量 `Path` 中增加 `C:\Tools\apache-maven-3.9.16\bin`。

新开 cmd：

```bat
mvn -version
```

能打出版本号即可。它会使用上面的 `JAVA_HOME`。

### Node.js 22

运行 `node-v22.23.5-x64.msi`。安装向导里保留 npm，并勾选加入 PATH。装完后新开 cmd：

```bat
node -v
npm -v
```

`node -v` 显示 `v22.23.5`。

### MySQL 8.4

`mysql-8.4.13-winx64.zip` 是压缩包，解压到 `C:\mysql-8.4.13-winx64`。在该目录新建 `my.ini`：

```ini
[mysqld]
basedir=C:/mysql-8.4.13-winx64
datadir=C:/mysql-8.4.13-winx64/data
port=3306
bind-address=127.0.0.1
character-set-server=utf8mb4
collation-server=utf8mb4_unicode_ci
default-time-zone=+08:00
log_bin_trust_function_creators=1
```

用管理员 cmd 初始化数据目录并注册服务。初始化时生成的临时 root 口令写在 `data` 目录的 `.err` 日志里，由信息科保管，不要写进 `deploy\.env`。

```bat
cd /d C:\mysql-8.4.13-winx64\bin
mysqld --defaults-file=C:\mysql-8.4.13-winx64\my.ini --initialize --console
mysqld --install MySQL84 --defaults-file=C:\mysql-8.4.13-winx64\my.ini
net start MySQL84
```

在「服务」里确认 `MySQL84` 正在运行。在系统变量 `Path` 中加入 `C:\mysql-8.4.13-winx64\bin`。新开 cmd 后执行 `mysql --version`，能看到 `8.4.13`。

用临时口令登录后，立刻改成信息科自己保管的 root 口令：

```sql
ALTER USER 'root'@'localhost' IDENTIFIED BY '信息科设置的 root 口令';
```

## 4. 配置 MySQL

用 root 登录：

```bat
mysql -u root -p
```

在 MySQL 提示符中执行：

```sql
CREATE DATABASE IF NOT EXISTS cardiology_bed
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
SET PERSIST default_time_zone = '+08:00';
SET PERSIST log_bin_trust_function_creators = 1;
```

`default_time_zone=+08:00` 让库内时间按北京时间解释。`log_bin_trust_function_creators=1` 在开启 binlog 时必须设置，否则第一次启动无法创建审计触发器，后端窗口会报 Flyway 失败。

上一节的 `C:\mysql-8.4.13-winx64\my.ini` 已经写了时区、字符集和 `log_bin_trust_function_creators`。若之后改过该文件，在「服务」里重新启动 `MySQL84`。

`bind-address=127.0.0.1` 表示数据库只给这台 Windows 本机使用。业务账号在下一节创建，要等 `deploy\.env` 生成之后，使用文件里的口令。

## 5. 更新 chungwei 目录

在 Windows 上进入已经克隆好的目录，例如 `D:\chungwei`。这个目录里应能看到 `start.bat`、`stop.bat`、`backend`、`frontend`、`deploy`。在该目录打开 cmd：

```bat
git fetch origin
git checkout cursor/cardiology-bed-reservation-6ff8
git pull origin cursor/cardiology-bed-reservation-6ff8
```

拉下来的 `start.bat` 和 `stop.bat` 必须仍是仓库里的文件。不要用记事本另存，以免换行被改掉。判断方法见文末「常见失败」。

## 6. 生成 deploy\.env 和初始管理员口令

在 chungwei 目录打开 PowerShell：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\deploy\prepare-windows-env.ps1
```

若还没有 `deploy\.env`，脚本会先生成它，再补齐空着的项。生成结果在 `deploy\.env`，这个文件不要提交到 Git，也不要发到聊天工具。

用记事本打开 `deploy\.env`，核对这些项：

| 项 | 含义 |
| --- | --- |
| `DB_USERNAME` | 默认 `bed_app`。这是程序使用的数据库账号 |
| `DB_PASSWORD` | 脚本生成的数据库口令。建库用户时原样复制 |
| `DB_URL` | 默认连本机 `127.0.0.1:3306/cardiology_bed`，时区 `Asia/Shanghai` |
| `ADMIN_USERNAME` | 默认 `bedadmin`。第一次登录的用户名 |
| `ADMIN_PASSWORD` | 脚本生成的初始管理员口令。窗口不显示这行 |

口令策略是 8 到 64 位，同时含大写字母、小写字母和数字。脚本生成的 `ADMIN_PASSWORD` 已满足。若这项仍是空的，启动窗口会停住并提示编辑 `deploy\.env`。

`deploy\.env` 里可能还有一项 `MYSQL_ROOT_PASSWORD`。那是随机占位，不是这台 Windows 上 MySQL root 的真实口令。root 仍用安装 MySQL 时信息科设置的口令。

然后用 root 创建程序账号，口令与文件中的 `DB_PASSWORD` 完全一致（下面用占位符表示，请替换，不要加多余空格）：

```sql
CREATE USER 'bed_app'@'127.0.0.1' IDENTIFIED BY '这里换成 DB_PASSWORD';
CREATE USER 'bed_app'@'localhost' IDENTIFIED BY '这里换成 DB_PASSWORD';
GRANT ALL PRIVILEGES ON cardiology_bed.* TO 'bed_app'@'127.0.0.1';
GRANT ALL PRIVILEGES ON cardiology_bed.* TO 'bed_app'@'localhost';
FLUSH PRIVILEGES;
```

若 `DB_USERNAME` 不是 `bed_app`，两处用户名改成文件里的值。

可以用这个账号自测：

```bat
mysql -u bed_app -p -h 127.0.0.1 cardiology_bed
```

能进入 `mysql>` 即可。库可以是空的，表由程序第一次启动时自动创建。

## 7. 双击 start.bat

在资源管理器中进入 chungwei，双击 `start.bat`。只双击这个文件。

第一次启动会做这些事：

1. 检查 PowerShell、`java`、`node`、`npm`。缺少任何一项会停住并说明缺什么。
2. 再次检查 `deploy\.env`。`ADMIN_PASSWORD` 或 `DB_URL` 为空则停住。
3. 若还没有 `backend\target\cardiology-bed.jar`，用 Maven 构建后端。这一步会比较久，窗口停在「正在构建后端，首次会比较久。」
4. 若还没有 `frontend\node_modules`，执行 `npm ci` 安装前端依赖。
5. 监听 `0.0.0.0`，并打开两个窗口：一个是接口，一个是页面。

说明窗口打印的地址格式如下。`192.168.1.20` 只是例子，以窗口里 `ipconfig` 读到的 IPv4 为准。以 `127.` 开头的地址和 `169.254` 自动地址不会列在局域网下面。有多块网卡时，每一块各占一行。

```text
监听地址: 0.0.0.0
页面:
  本机访问: http://127.0.0.1:5173
  局域网访问:
  http://192.168.1.20:5173
接口:
  本机访问: http://127.0.0.1:8080
  局域网访问:
  http://192.168.1.20:8080
```

在这台服务器的浏览器打开页面地址 `http://127.0.0.1:5173`，应看到「心血管内科住院床位预约」登录页。接口健康检查是 `http://127.0.0.1:8080/api/health`，返回里 `database` 为 `UP` 表示已经连上 `cardiology_bed`。Swagger 为 `http://127.0.0.1:8080/swagger-ui.html`。

说明窗口最后会停在「请按任意键继续」。按键只关闭这份说明，接口窗口和页面窗口继续运行。这两个窗口要留着。

用 `ADMIN_USERNAME` 和 `ADMIN_PASSWORD` 登录。第一次登录会要求修改密码。改完后不要再使用初始口令。

## 8. 防火墙

数据库端口 3306 只保留本机。防火墙里不为 3306 添加入站允许规则。

病区电脑访问页面时，放行本机入站 TCP **5173**。把医院局域网识别为「专用网络」或「域网络」后再添加规则，避免规则加在「公用」上却没有生效。

可以用管理员 PowerShell：

```powershell
New-NetFirewallRule -DisplayName "床位预约页面 5173" -Direction Inbound -Protocol TCP -LocalPort 5173 -Action Allow -Profile Domain,Private
```

接口 8080 由本机页面转发，同一局域网的日常使用只开页面即可。若其他电脑还要直接打开 Swagger 或调用接口，再单独放行 TCP 8080，范围限于病区网段：

```powershell
New-NetFirewallRule -DisplayName "床位预约接口 8080" -Direction Inbound -Protocol TCP -LocalPort 8080 -Action Allow -Profile Domain,Private
```

图形界面路径：「Windows 安全中心 → 防火墙和网络保护 → 高级设置 → 入站规则 → 新建规则 → 端口 → TCP → 特定本地端口 5173 → 允许连接」。

## 9. 同一局域网的浏览器

服务器说明窗口里「局域网访问」下面的页面地址，就是其他电脑要打开的地址，形如：

```text
http://192.168.1.20:5173
```

在病区电脑的浏览器地址栏输入这一行。能看到同一张登录页即表示网络和防火墙已通。请使用窗口打印出来的地址，不要改成 127.0.0.1。127.0.0.1 只在服务器自己这台电脑上有效。

其他电脑不需要安装 JDK、Maven、Node 或 MySQL。

## 10. 停止

双击 chungwei 目录里的 `stop.bat`。窗口会结束页面端口 5173 和接口端口 8080 上的监听，并提示「已停止页面 5173 和接口 8080。」按任意键关闭这个停止窗口。

下次再双击 `start.bat` 即可启动。已经构建好的后端和已经安装的前端依赖会直接复用。

## 11. 常见失败

### 双击后出现残句或乱码

窗口里出现 `neg`、`node_modules`、`npm`、`if` 这种不成句的英文，或者中文变成乱码命令，最后停在「请按任意键继续」。这是 `start.bat` 的换行被存成了 Unix 换行，或文件丢了 UTF-8 BOM。

处理：在 chungwei 目录重新执行第 5 节的 `git pull`，确认双击的是刚拉下来的 `start.bat`。不要把 `start.bat` 用「另存为」保存。仓库里的脚本本身带 CRLF 和 UTF-8 BOM。

### 未安装 JDK、Maven、Node 或 MySQL

| 窗口提示 | 处理 |
| --- | --- |
| 未找到 Java | 安装 JDK 21，配好 `JAVA_HOME` 和 Path，重新打开资源管理器后再双击 |
| 未找到 Node.js 或未找到 npm | 安装 Node.js 22，保留 npm，确认 Path 后重新打开资源管理器 |
| 未找到 Maven，且后端 jar 不存在 | 安装 Maven 并加入 Path。若 jar 已经构建过，则不再需要当场调用 Maven |
| 未找到 PowerShell | 使用 Windows 11 自带的 Windows PowerShell |
| 后端窗口报数据库连接失败，或健康检查不是 `database: UP` | 确认 MySQL84 正在运行，库 `cardiology_bed` 已建好，`bed_app` 的口令与 `deploy\.env` 的 `DB_PASSWORD` 一致 |
| 后端窗口报触发器或 Flyway 失败 | 确认已执行 `SET PERSIST log_bin_trust_function_creators = 1`，并且 `default_time_zone` 为 `+08:00`，然后重启 MySQL 服务后再双击 `start.bat` |

### 端口已被占用

说明窗口出现「端口 8080 已在监听。请先双击 stop.bat。」或同样的 5173 提示时，先双击 `stop.bat`，等它提示已停止，再双击 `start.bat`。

若停止后仍然提示占用，在 cmd 中查看是谁在监听：

```bat
netstat -ano | findstr ":8080"
netstat -ano | findstr ":5173"
```

`LISTENING` 那一行最后一列是进程号。确认是上次留下的本系统进程后，再结束它。不要结束无关的医院业务进程。

### 页面能开，登录失败

看接口窗口的最后几行。数据库未就绪时，页面窗口可能已经打开，但登录没有数据。先双击 `stop.bat`，按第 4 节和第 6 节核对 MySQL 与 `deploy\.env`，再启动。

初始管理员只在第一次成功连上数据库、且 `ADMIN_USERNAME` 与 `ADMIN_PASSWORD` 都有值时创建。创建之后再改 `.env` 里的口令，不会重置已经建好的账号。
