# Windows 10 部署说明

本文给医院信息科，说明如何在 Windows 10 上安装并启动心血管内科住院床位预约。日常启动用仓库根目录的 `start.bat`，停止用同目录的 `stop.bat`。

页面端口是 **5173**，接口端口是 **8080**。两个端口都监听 `0.0.0.0`。病区电脑打开页面地址即可，页面会把接口转到本机 8080。

程序目录指放有 `start.bat` 的仓库根目录，例如 `D:\chungwei`。下文把这个目录称为 chungwei。

## 1. 准备的软件

Windows 10 上需要这四样，并且都能在新打开的 cmd 里执行：

| 软件 | 要求 |
| --- | --- |
| JDK | Temurin 21.0.13。`java -version` 能看到 21 |
| Maven | 3.9.16。能执行 `mvn -version`。首次启动要它来构建后端 |
| Node.js | 22.23.5，安装时保留 npm。`node -v` 为 `v22.23.5` |
| MySQL | 8.4.13。服务 `MySQL84` 已启动，只接受本机连接 |

更新代码还需要本机已安装 Git，能在 chungwei 目录执行 `git pull`。Windows 10 自带 Windows PowerShell，不需要另外安装。

## 2. 安装包

四份安装包在 Mac 的 `/Users/a123/Documents/chungwei/windows-installers`。Mac 不在线时，使用事先拷到 Windows 的同一批文件，例如 `D:\installers`，文件名保持不变。

| 文件名 | 用途 |
| --- | --- |
| `OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.msi` | Temurin JDK 21.0.13 |
| `apache-maven-3.9.16-bin.zip` | Apache Maven 3.9.16 |
| `node-v22.23.5-x64.msi` | Node.js 22.23.5 |
| `mysql-8.4.13-winx64.zip` | MySQL 8.4.13 |

## 3. 在 Windows 10 上安装

每装完一项并改过环境变量后，关掉已经打开的 cmd 和资源管理器，再重新打开后检查。双击 `start.bat` 时，cmd 用的是资源管理器启动时的 Path。

### JDK 21

双击 `OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.msi`，按向导安装 Temurin JDK 21.0.13。默认目录一般是：

`C:\Program Files\Eclipse Adoptium\jdk-21.0.13.1-hotspot`

装完先不要关安装程序的完成页，到资源管理器里确认这个目录存在，里面有 `bin\java.exe`。后面的 `JAVA_HOME` 就填这个目录，不要写成 `bin`。

### Maven

在 `C:\` 下新建文件夹 `Tools`。右键 `apache-maven-3.9.16-bin.zip`，点「全部解压缩」，目标选 `C:\Tools`。解压后的目录是：

`C:\Tools\apache-maven-3.9.16`

确认其中有 `bin\mvn.cmd`。

### Node.js 22

双击 `node-v22.23.5-x64.msi`。向导里保留 npm，并勾选 “Add to PATH”。装完后默认目录是 `C:\Program Files\nodejs\`。

### MySQL 8.4

`mysql-8.4.13-winx64.zip` 是压缩包。右键点「全部解压缩」，解压到 `C:\mysql-8.4.13-winx64`。在该目录新建文本文件，改名为 `my.ini`（扩展名必须是 `.ini`，不能是 `.ini.txt`）。用记事本写入：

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

`default-time-zone=+08:00` 让库内时间按北京时间解释。`log_bin_trust_function_creators=1` 在开启 binlog 时必须有，否则第一次启动无法创建审计触发器。`bind-address=127.0.0.1` 表示数据库只给这台电脑使用。

用管理员身份打开 cmd：点开始菜单，输入 `cmd`，在「命令提示符」上右键，点「以管理员身份运行」，用户账户控制点「是」。执行：

```bat
cd /d C:\mysql-8.4.13-winx64\bin
mysqld --defaults-file=C:\mysql-8.4.13-winx64\my.ini --initialize --console
mysqld --install MySQL84 --defaults-file=C:\mysql-8.4.13-winx64\my.ini
net start MySQL84
```

初始化时生成的临时 root 口令会出现在这个窗口，也会写在 `C:\mysql-8.4.13-winx64\data` 里的 `.err` 日志中。由信息科保管，不要写进 `deploy\.env`。

打开服务：按 `Win+R`，输入 `services.msc`，回车。在列表里找到 `MySQL84`，状态应为「正在运行」，启动类型设为「自动」。

用临时口令登录后，立刻改成信息科自己保管的 root 口令：

```bat
mysql -u root -p
```

```sql
ALTER USER 'root'@'localhost' IDENTIFIED BY '信息科设置的 root 口令';
```

## 4. 设置系统环境变量 JAVA_HOME 和 Path

这里改的是系统变量，对所有用户生效。只改用户变量时，从资源管理器双击 `start.bat` 仍可能找不到命令。

1. 在桌面或文件资源管理器左侧找到「此电脑」。
2. 右键「此电脑」，点「属性」。
3. 打开的「系统」窗口里，点左侧「高级系统设置」。若没有左侧栏，点窗口里的「高级系统设置」链接。
4. 用户账户控制点「是」。
5. 「系统属性」停在「高级」选项卡。点右下角「环境变量」。
6. 窗口下半部分标题是「系统变量」。后面的新建和编辑都在这一半进行。

也可以从「控制面板 → 系统和安全 → 系统 → 高级系统设置 → 环境变量」进入同一步。

### 新建 JAVA_HOME

1. 在「系统变量」区域点「新建」。
2. 「变量名」填 `JAVA_HOME`。
3. 「变量值」填 JDK 目录，例如 `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.1-hotspot`。不要加 `\bin`，不要加英文引号。
4. 点「确定」。系统变量列表里应能看到 `JAVA_HOME`。

### 编辑系统 Path

1. 在「系统变量」列表里点中名为 `Path` 的那一行。
2. 点「编辑」。Windows 10 打开的是可逐条编辑的列表。
3. 点右侧「新建」，输入 `%JAVA_HOME%\bin`，回车。
4. 再点「新建」，输入 `C:\Tools\apache-maven-3.9.16\bin`，回车。
5. 再点「新建」，输入 `C:\mysql-8.4.13-winx64\bin`，回车。
6. 看列表里是否已有 `C:\Program Files\nodejs\`。没有就再「新建」这一条。这是 `node-v22.23.5-x64.msi` 勾选 Add to PATH 后通常会写入的位置。
7. 点「确定」关闭编辑窗口。
8. 再点「确定」关闭环境变量窗口，再点「确定」关闭系统属性。

若「编辑」打开的是一行很长的文本而不是列表，那是旧式对话框。把光标移到现有内容的最末尾，先确认末尾有一个分号，再接上：

```text
%JAVA_HOME%\bin;C:\Tools\apache-maven-3.9.16\bin;C:\mysql-8.4.13-winx64\bin;C:\Program Files\nodejs\;
```

不要删掉原来已有的路径。

关掉所有 cmd 和资源管理器。开始菜单里重新打开「命令提示符」，执行：

```bat
java -version
mvn -version
node -v
npm -v
mysql --version
```

应分别看到 21、Maven 3.9.16、`v22.23.5`、npm 的版本号，以及 `8.4.13`。仍提示不是内部或外部命令时，注销 Windows 后再打开 cmd 检查一次。

## 5. 建库 cardiology_bed

用改好的 root 口令登录：

```bat
mysql -u root -p
```

在 `mysql>` 中执行：

```sql
CREATE DATABASE IF NOT EXISTS cardiology_bed
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
SET PERSIST default_time_zone = '+08:00';
SET PERSIST log_bin_trust_function_creators = 1;
```

`SET PERSIST` 把 `+08:00` 和 `log_bin_trust_function_creators=1` 写进服务器配置，重启 MySQL 后仍然有效。`my.ini` 里已经有同样两项。库先保持为空，表由程序第一次启动时创建。

业务账号要等下一节生成 `deploy\.env` 之后再创建，口令以文件里的 `DB_PASSWORD` 为准。

## 6. 更新 chungwei 目录

在 Windows 上进入已经克隆好的目录，例如 `D:\chungwei`。这个目录里应能看到 `start.bat`、`stop.bat`、`backend`、`frontend`、`deploy`。在该目录打开 cmd：

```bat
git fetch origin
git checkout cursor/cardiology-bed-reservation-6ff8
git pull origin cursor/cardiology-bed-reservation-6ff8
```

拉下来的 `start.bat` 和 `stop.bat` 必须仍是仓库里的文件。不要用记事本「另存为」，以免换行被改掉。

## 7. 生成 deploy\.env 和 ADMIN_PASSWORD

在 chungwei 目录打开 Windows PowerShell（开始菜单输入 `powershell`）：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\deploy\prepare-windows-env.ps1
```

若还没有 `deploy\.env`，脚本会先生成它，再补齐空着的项。文件位置是 `deploy\.env`。不要提交到 Git，也不要发到聊天工具。

用记事本打开 `deploy\.env`，核对这些项：

| 项 | 含义 |
| --- | --- |
| `DB_USERNAME` | 默认 `bed_app`。程序使用的数据库账号 |
| `DB_PASSWORD` | 脚本生成的数据库口令。建用户时原样复制 |
| `DB_URL` | 默认连本机 `127.0.0.1:3306/cardiology_bed`，时区 `Asia/Shanghai` |
| `ADMIN_USERNAME` | 默认 `bedadmin`。第一次登录的用户名 |
| `ADMIN_PASSWORD` | 脚本生成的初始管理员口令。启动窗口不显示这行 |

口令策略是 8 到 64 位，同时含大写字母、小写字母和数字。脚本生成的 `ADMIN_PASSWORD` 已满足。若这项仍是空的，双击 `start.bat` 会停住并提示编辑 `deploy\.env`。

`deploy\.env` 里的 `MYSQL_ROOT_PASSWORD` 是随机占位，不是这台 Windows 上 MySQL root 的真实口令。root 仍用上一节信息科设置的口令。

回到 `mysql -u root -p`，创建程序账号。下面的口令换成 `DB_PASSWORD` 的原文，不要加空格或引号：

```sql
CREATE USER 'bed_app'@'127.0.0.1' IDENTIFIED BY '这里换成 DB_PASSWORD';
CREATE USER 'bed_app'@'localhost' IDENTIFIED BY '这里换成 DB_PASSWORD';
GRANT ALL PRIVILEGES ON cardiology_bed.* TO 'bed_app'@'127.0.0.1';
GRANT ALL PRIVILEGES ON cardiology_bed.* TO 'bed_app'@'localhost';
FLUSH PRIVILEGES;
```

若 `DB_USERNAME` 不是 `bed_app`，两处用户名改成文件里的值。自测：

```bat
mysql -u bed_app -p -h 127.0.0.1 cardiology_bed
```

能进入 `mysql>` 即可。

## 8. 双击 start.bat

打开文件资源管理器，进入 chungwei，双击 `start.bat`。只双击这个文件。

第一次启动会做这些事：

1. 检查 PowerShell、`java`、`node`、`npm`。缺少任何一项会停住并说明缺什么。
2. 检查 `deploy\.env`。`ADMIN_PASSWORD` 或 `DB_URL` 为空则停住。
3. 若还没有 `backend\target\cardiology-bed.jar`，用 Maven 构建后端。窗口停在「正在构建后端，首次会比较久。」
4. 若还没有 `frontend\node_modules`，执行 `npm ci` 安装前端依赖。
5. 监听 `0.0.0.0`，并打开两个窗口：一个是接口 8080，一个是页面 5173。

说明窗口打印的地址格式如下。`192.168.1.20` 只是例子，以窗口里读到的 IPv4 为准。以 `127.` 开头的地址和 `169.254` 自动地址不会列在局域网下面。有多块网卡时，每一块各占一行。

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

在这台电脑的浏览器打开 `http://127.0.0.1:5173`，应看到「心血管内科住院床位预约」登录页。接口健康检查是 `http://127.0.0.1:8080/api/health`，返回里 `database` 为 `UP` 表示已经连上 `cardiology_bed`。

说明窗口最后会停在「请按任意键继续」。按键只关闭这份说明，接口窗口和页面窗口继续运行。这两个窗口要留着。

用 `ADMIN_USERNAME` 和 `ADMIN_PASSWORD` 登录。第一次登录会要求修改密码。

## 9. 同一局域网访问

先把这台电脑所在的医院网络标成专用网络：开始菜单 → 「设置」→ 「网络和 Internet」→ 「以太网」或「WLAN」→ 点当前连接 → 「网络配置文件」选「专用」。

数据库端口 3306 只保留本机，不为 3306 建立入站允许规则。

病区电脑要打开页面，放行本机入站 TCP 5173：

1. 控制面板 → 「系统和安全」→ 「Windows Defender 防火墙」。
2. 左侧点「高级设置」。
3. 左侧点「入站规则」，右侧点「新建规则」。
4. 选「端口」，下一步。选「TCP」，「特定本地端口」填 `5173`，下一步。
5. 选「允许连接」，下一步。勾选「域」和「专用」，下一步。
6. 名称填「床位预约页面 5173」，完成。

也可以用管理员 PowerShell：

```powershell
New-NetFirewallRule -DisplayName "床位预约页面 5173" -Direction Inbound -Protocol TCP -LocalPort 5173 -Action Allow -Profile Domain,Private
```

接口 8080 由本机页面转发。病区电脑日常只开 5173。其他电脑要直接打开 Swagger 时，再用同样步骤放行 TCP 8080。

服务器说明窗口里「局域网访问」下面的页面地址，就是其他电脑要打开的地址，形如：

```text
http://192.168.1.20:5173
```

在病区电脑的浏览器地址栏输入这一行。能看到同一张登录页即表示网络和防火墙已通。使用窗口打印出来的地址。`127.0.0.1` 只在服务器自己这台电脑上有效。其他电脑不需要安装 JDK、Maven、Node 或 MySQL。

## 10. 停止

双击 chungwei 目录里的 `stop.bat`。窗口会结束页面端口 5173 和接口端口 8080 上的监听，并提示「已停止页面 5173 和接口 8080。」按任意键关闭这个停止窗口。

下次再双击 `start.bat` 即可启动。已经构建好的后端和已经安装的前端依赖会直接复用。

## 11. 常见失败

### 双击后出现残句或乱码

窗口里出现 `neg`、`node_modules`、`npm`、`if` 这种不成句的英文，或者中文变成乱码命令，最后停在「请按任意键继续」。这是 `start.bat` 的换行被存成了 Unix 换行，或文件丢了 UTF-8 BOM。

处理：在 chungwei 目录重新执行第 6 节的 `git pull`，确认双击的是刚拉下来的 `start.bat`。不要把 `start.bat` 用记事本另存。仓库里的脚本带 CRLF 和 UTF-8 BOM。

### 未安装 JDK、Maven、Node 或 MySQL

| 窗口提示 | 处理 |
| --- | --- |
| 未找到 Java | 安装 Temurin JDK 21.0.13，按第 4 节建系统变量 `JAVA_HOME` 和 `%JAVA_HOME%\bin`，重新打开资源管理器后再双击 |
| 未找到 Node.js 或未找到 npm | 安装 `node-v22.23.5-x64.msi`，确认系统 Path 有 `C:\Program Files\nodejs\` |
| 未找到 Maven，且后端 jar 不存在 | 解压 `apache-maven-3.9.16-bin.zip`，把 `C:\Tools\apache-maven-3.9.16\bin` 加入系统 Path |
| 未找到 PowerShell | 使用 Windows 10 开始菜单里的 Windows PowerShell |
| 后端窗口报数据库连接失败，或健康检查不是 `database: UP` | 在 `services.msc` 确认 MySQL84 正在运行，库 `cardiology_bed` 已建好，`bed_app` 的口令与 `deploy\.env` 的 `DB_PASSWORD` 一致 |
| 后端窗口报触发器或 Flyway 失败 | 确认已执行 `SET PERSIST log_bin_trust_function_creators = 1`，并且 `default_time_zone` 为 `+08:00`，然后在服务里重新启动 MySQL84，再双击 `start.bat` |

环境变量只加在「用户变量」里时，从资源管理器双击仍会提示找不到 Java。回到第 4 节，改「系统变量」里的 `JAVA_HOME` 和 `Path`。

### 端口已被占用

说明窗口出现「端口 8080 已在监听。请先双击 stop.bat。」或同样的 5173 提示时，先双击 `stop.bat`，等它提示已停止，再双击 `start.bat`。

若停止后仍然提示占用，在 cmd 中查看是谁在监听：

```bat
netstat -ano | findstr ":8080"
netstat -ano | findstr ":5173"
```

`LISTENING` 那一行最后一列是进程号。确认是上次留下的本系统进程后，再结束它。

### 页面能开，登录失败

看接口窗口的最后几行。数据库未就绪时，页面窗口可能已经打开，但登录没有数据。先双击 `stop.bat`，按第 5 节和第 7 节核对 MySQL 与 `deploy\.env`，再启动。

初始管理员只在第一次成功连上数据库、且 `ADMIN_USERNAME` 与 `ADMIN_PASSWORD` 都有值时创建。创建之后再改 `.env` 里的口令，不会重置已经建好的账号。
