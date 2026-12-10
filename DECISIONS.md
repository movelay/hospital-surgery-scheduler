# 默认规则

未在需求中写死的行为按下列可配置规则实现。

- 新提交是否进入审核由 `appointment.review.enabled` 决定，默认开启。开关只影响之后的新提交，已在待审核的单据仍须审核人处理。管理员角色不包含 `appointment:review`，显式授予会记审计。
- 预留成功后 `appointment.autoPendingNotify=true` 时进入待通知。
- `admission.requireConfirm=false`。为 true 时，只有患者已确认、延期或超期状态可以办理入院。
- 预计出院当日仍视为在院。新预留必须从预计出院日的次日开始。变更预计出院日只提醒后续预约，不自动取消。
- 预留超过截止日期只发提醒，不取消住院资格。超期未入院任务也不自动取消预约。
- 列表按计划入院日和编号排列，不按优先级排序。紧急和急危重症只提示“请走急诊流程”，系统不决定收治顺序。
- 同名只提示，不合并、不拦截。相同电话只提示，不合并。身份证开启后按哈希精确匹配既有患者。已有未结束预约时，须确认 `acknowledgeDuplicate` 才能继续，确认不等于合并身份。
- 身份证默认不采集。管理员把 `patient.idCard.enabled` 设为 true 后才接受录入，查看时脱敏；明文查看需要 `patient:sensitive:view` 并写审计。
- 姓名明文保存以便检索，无临床查看权时接口脱敏。电话、身份证、地址、诊断、摘要和通话内容使用 AES-GCM。检索用 HMAC。`FIELD_KEY`、`HASH_KEY`、`BACKUP_KEY` 只来自环境变量。
- 导出权限是 `stats:export`，护士长和科主任拥有，管理员默认没有。导出不含电话、身份证、地址和诊断。姓名按临床权限决定是否完整。没有“不脱敏导出”。
- 公共看板接口本身不返回姓名、电话和诊断。WebSocket 只广播床位编号和状态。
- `bed_reservation_day` 用床位加日期做主键，阻止同一天重叠预留。释放时删除这些技术行；业务预留行改为 RELEASED 或 CONVERTED，不物理删除。
- 同一床位、同一患者的有效入住由生成列唯一约束限制。分配使用事务和 `SELECT ... FOR UPDATE`。加锁顺序为患者、床位、预约。
- 审计、登录、备份和状态类日志有触发器禁止更新和删除。恢复不替换这些日志。恢复须具备 `backup:restore`，确认文字精确为“确认恢复”，并且 `acknowledgeRisk=true`。
- 定时备份默认每天 02:00（Asia/Shanghai），单实例。保留天数默认 30。失败通知有 `backup:view` 的用户。
- 角色权限连接表按当前集合替换。临床业务数据不物理删除。
- HIS 适配即使 `his.integration.enabled=true` 也不连接外部库。界面提示床位由人工维护。
- 初始管理员只在 `ADMIN_USERNAME` 和 `ADMIN_PASSWORD` 都存在且用户尚不存在时创建，不重置已有口令，首次必须改密。口令使用 BCrypt。
- 连续失败 5 次锁定 15 分钟。空闲 30 分钟或绝对 12 小时后令牌失效。改密、退出和停用会增加会话版本。
- Swagger 默认开启，便于验收。对院外暴露时应关闭。
- 演示数据仅在 `DEMO_ENABLED=true` 且还没有病区时写入，内容是虚构的。
- MySQL 开启 binlog 时，创建审计触发器需要 `log_bin_trust_function_creators=1`，或由具备相应权限的账号执行迁移。
