# 部署说明

系统面向院内局域网。数据库名 `cardiology_bed`。应用时区 Asia/Shanghai。静态资源随前端构建产物发布，运行时不访问互联网。

## 依赖

- MySQL 8.0，字符集 utf8mb4，`default-time-zone=+08:00`
- 开启 binlog 时设置 `log_bin_trust_function_creators=1`，否则 Flyway 无法创建防篡改触发器
- Java 21
- 构建前端需要 Node.js 22
- 可选 Docker Compose

## 密钥

```bash
cd deploy
sh gen-env.sh
```

Windows 使用 `powershell -File gen-env.ps1`。然后编辑 `deploy/.env`，填写 `ADMIN_PASSWORD`。不要把该文件提交到 Git。

非 Docker 时还要设置 `DB_URL`，例如：

```text
jdbc:mysql://127.0.0.1:3306/cardiology_bed?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&connectionTimeZone=Asia/Shanghai
```

先创建数据库和仅限本机访问的账号，授予该库权限。不要把 root 口令交给应用。

## Docker

在 `deploy` 目录：

```bash
docker compose --env-file .env up -d --build
```

MySQL 不映射到宿主机。页面在 `http://<服务器>:8088/`。Swagger 在同主机的 `/swagger-ui.html`。备份在卷 `backups`。

## Linux 不使用 Docker

1. 安装 MySQL，导入空库，设置上面的服务器参数。
2. 准备 `deploy/.env`，并增加 `DB_URL`。
3. `chmod +x deploy/linux-start.sh && ./deploy/linux-start.sh`
4. 在 `frontend` 执行 `npm ci && npm run build`。
5. 把 `frontend/dist` 放到 `/var/www/cardiology-bed`，使用 `deploy/nginx.conf`。

## Windows 11

信息科在 Windows 11 上的安装、建库、防火墙和双击启动步骤见 [Windows 11 部署说明](windows-deploy.md)。Windows 10 见 [Windows 10 部署说明](windows10-deploy.md)。

在资源管理器里双击仓库根目录的 `start.bat`，启动的是心血管内科住院床位预约：后端接口和前端页面各开一个窗口。这次双击只监听 5173 和 8080。`start.sh` 和 `start-server.command` 是 Linux / macOS 脚本，不能交给 cmd。

先装好这些软件，并让 MySQL 8 已在本机运行：

- JDK 21
- Maven
- Node.js 22（安装时保留 npm）
- MySQL 8，库名 `cardiology_bed`，账号与 `deploy\.env` 里的 `DB_USERNAME` / `DB_PASSWORD` 一致

第一次双击时，如果还没有 `deploy\.env`，脚本会生成它，把初始管理员口令写进 `ADMIN_PASSWORD`，并写入本机 `DB_URL`。窗口只提示去记事本查看该文件，不把口令打在屏幕上。数据库账号需要事先建好，脚本不会改 MySQL 的 root 口令。

启动之后服务监听 `0.0.0.0`。说明窗口打印：

```text
监听地址: 0.0.0.0
页面:
  本机访问: http://127.0.0.1:5173
  局域网访问:
  http://内网IP:5173
接口:
  本机访问: http://127.0.0.1:8080
  局域网访问:
  http://内网IP:8080
```

用浏览器打开页面地址。页面把 `/api` 和 `/ws` 转到本机 8080。Swagger 为 `http://127.0.0.1:8080/swagger-ui.html`。说明窗口按任意键只会关掉说明，后端窗口和页面窗口继续运行。停止时双击同目录的 `stop.bat`，它结束 5173 和 8080 上的监听。

`start.bat` 和 `stop.bat` 使用 CRLF，并带 UTF-8 BOM，避免 cmd 把 Unix 换行吃掉后报出 `neg`、`node_modules`、`npm`、`if` 这类残句，也避免中文变成乱码命令。

更新已有目录（例如 `D:\...\chungwei`）时，在该目录打开 cmd：

```bat
git fetch origin
git checkout cursor/cardiology-bed-reservation-6ff8
git pull origin cursor/cardiology-bed-reservation-6ff8
```

拉下来之后再双击新的 `start.bat`。若窗口仍出现残句，确认打开的是这次提交里的文件，而不是旧副本。

已安装 Nginx 时，也可以继续用 `deploy\windows-start.ps1` 只启动后端，再把 `frontend\dist` 交给 `deploy\nginx.conf`（页面端口 8088）。日常双击使用上面的 5173 和 8080。

## 开发机

后端读取环境变量后在 `backend` 执行 `mvn spring-boot:run`。前端在 `frontend` 执行 `npm run dev`，地址 `http://127.0.0.1:5173`。Vite 把 `/api` 和 `/ws` 代理到 `127.0.0.1:8080`。

## 局域网和 HTTPS

只把 Nginx 端口开放给病区网段。不要把 3306 暴露到办公网以外。院内 HTTPS 使用信息科签发的证书，配置示例写在两个 `nginx.conf` 的注释中。启用后把 `CORS_ORIGINS` 改成实际的 https 源。证书私钥放在服务器上，不进入仓库。

## 初始管理员

第一次成功启动且两个变量都有值时，才会创建 `ADMIN_USERNAME`。登录后立即改密。之后不要再依赖初始口令。
