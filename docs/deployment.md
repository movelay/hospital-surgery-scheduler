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

## Windows 不使用 Docker

1. 安装 MySQL 8、JDK 21、Maven 和 Node.js 22。
2. 用 `gen-env.ps1` 生成 `deploy/.env`，补上 `ADMIN_PASSWORD` 和 `DB_URL`。
3. 在 PowerShell 中执行 `deploy/windows-start.ps1`。
4. 在 `frontend` 执行 `npm ci` 和 `npm run build`，用 Nginx for Windows 加载 `deploy/nginx.conf`。

## 开发机

后端读取环境变量后在 `backend` 执行 `mvn spring-boot:run`。前端在 `frontend` 执行 `npm run dev`，地址 `http://127.0.0.1:5173`。Vite 把 `/api` 和 `/ws` 代理到 `127.0.0.1:8080`。

## 局域网和 HTTPS

只把 Nginx 端口开放给病区网段。不要把 3306 暴露到办公网以外。院内 HTTPS 使用信息科签发的证书，配置示例写在两个 `nginx.conf` 的注释中。启用后把 `CORS_ORIGINS` 改成实际的 https 源。证书私钥放在服务器上，不进入仓库。

## 初始管理员

第一次成功启动且两个变量都有值时，才会创建 `ADMIN_USERNAME`。登录后立即改密。之后不要再依赖初始口令。
