# 管理员手册

系统管理员负责账号、授权、参数、字典、审计和备份。管理员默认不能审核预约，不能查看诊断明文，也不能导出临床名单。需要这些能力时，必须给具体角色单独授权，授权动作会记入审计。

## 初始化管理员

不要把初始口令写入数据库脚本或源码。启动前设置环境变量：

- `ADMIN_USERNAME`
- `ADMIN_PASSWORD`：至少 8 位，含大写、小写和数字

仅当该用户名尚不存在时，程序会创建账号并要求首次登录改密。已经存在的账号不会被重置。生成随机密钥可使用 `deploy/gen-env.sh` 或 `deploy/gen-env.ps1`，生成后仍要手工填写 `ADMIN_PASSWORD`。

## 用户和角色

在“用户”中新建账号并指定角色。新建和重置后对方必须改密，旧令牌失效。不要停用自己正在使用的账号。

在“角色权限”中调整权限。勾选“临床审核”前，页面会要求确认。管理员角色默认没有这一项。

## 参数

常用参数：

| 参数 | 默认 | 作用 |
| --- | --- | --- |
| appointment.review.enabled | true | 新提交是否待审核 |
| admission.requireConfirm | false | 是否必须患者确认后才能入院 |
| patient.idCard.enabled | false | 是否允许采集身份证 |
| security.session.idleMinutes | 30 | 空闲退出 |
| security.login.maxFailures | 5 | 失败锁定 |
| bed.reservation.maxDays | 30 | 单次预留最长天数 |
| backup.daily.time | 02:00 | 定时备份，时区 Asia/Shanghai |
| backup.retentionDays | 30 | 备份保留天数 |
| his.integration.enabled | false | 只是标记，不会因此连接 HIS |

序列号和看板版本不能手工修改。

## 病区和字典

床位数量在“病区床位”中增加，没有写死的上限。住院目的可以在字典中增补，分类用于统计：冠脉介入、电生理、结构性心脏病、心力衰竭、普通心内科。

## 审计

操作日志和登录日志只可查询。数据库触发器拒绝更新和删除。业务数据也不提供物理删除。

## 演示数据

`DEMO_ENABLED=true` 且库中还没有病区时，会写入一个虚构病区和一条草稿预约。生产环境保持 false。演示内容不是真实患者。
