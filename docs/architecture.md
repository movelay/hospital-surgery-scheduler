# 架构

```mermaid
flowchart LR
  browser[浏览器 Vue3]
  nginx[Nginx]
  api[Spring Boot API]
  ws[WebSocket 床位广播]
  db[(MySQL cardiology_bed)]
  files[加密备份文件]
  his[HIS 适配接口]

  browser --> nginx
  nginx --> api
  nginx --> ws
  api --> db
  ws --> api
  api --> files
  api --> his
  his -.->|第一阶段不连库| db
```

浏览器只访问院内 Nginx。Nginx 提供前端静态文件，并把 `/api`、`/ws` 和 Swagger 转到后端。后端是唯一写数据库的进程。敏感字段在应用内加密后再入库，密钥来自环境变量。备份写成加密文件，不把密钥和密文放在同一张表。

床位变更在事务提交后通过 WebSocket 广播床位编号和状态。客户端收到后重新读取看板。另有 15 秒版本轮询，避免连接断开后状态停滞。广播内容不含姓名、电话和诊断。

权限在每次请求时从数据库读取，不写进令牌。令牌只带用户编号和会话版本。临床审核检查 `appointment:review`，不检查是不是管理员。

HIS 第一阶段使用 `LocalManualHisAdapter`。患者查询、门诊、在院、出院、床位和人员同步都返回空结果，并说明未连接 HIS。系统只有一个数据源。
