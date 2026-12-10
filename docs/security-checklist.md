# 安全检查清单

上线前逐项确认。

- [ ] `DB_PASSWORD`、`JWT_SECRET`、`FIELD_KEY`、`HASH_KEY`、`BACKUP_KEY`、`ADMIN_PASSWORD` 只存在于环境或受控密钥系统，仓库和镜像历史中没有真实值。
- [ ] `FIELD_KEY` 与 `BACKUP_KEY` 是 32 字节的 Base64，且两者不同。
- [ ] 初始管理员已在首次登录时修改密码。
- [ ] 管理员角色没有 `appointment:review`、`patient:clinical:read`、`patient:sensitive:view`、`stats:export`。
- [ ] 身份证采集保持关闭，除非医院书面要求开启。
- [ ] 公共屏账号只有 `bed:board:public` 和必要的查看权，不能导出。
- [ ] 数据库账号不是 root。MySQL 不向院外发布端口。
- [ ] 已设置 `log_bin_trust_function_creators=1` 或由有权限的账号完成迁移，审计触发器存在。
- [ ] 备份目录权限仅限运行账号。已做一次校验和一次恢复演练。
- [ ] 若系统只在内网使用，Swagger 可保留；一旦映射到院外，设置 `APP_SWAGGER_ENABLED=false`。
- [ ] Nginx 使用院内证书启用 HTTPS。私钥不进入 Git。
- [ ] 浏览器只访问院内地址。没有接入外部统计、字体 CDN 或第三方云。
- [ ] 演示开关 `DEMO_ENABLED` 在生产为 false。
- [ ] 业务库定期由医院备份策略再次异地保存，应用内备份不是唯一副本。
