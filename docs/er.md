# 数据模型

库名 `cardiology_bed`，字符集 `utf8mb4`，时区 Asia/Shanghai。完整列、索引、唯一约束和外键以 `backend/src/main/resources/db/migration/V1__schema.sql` 为准。下图给出表和主要关系。

```mermaid
erDiagram
  sys_user ||--o{ sys_user_role : has
  sys_role ||--o{ sys_user_role : has
  sys_role ||--o{ sys_role_permission : has
  sys_permission ||--o{ sys_role_permission : has
  medical_group ||--o{ sys_user : leader
  ward ||--o{ room : contains
  room ||--o{ bed : contains
  ward ||--o{ bed : locates
  patient ||--o{ admission_appointment : books
  admission_appointment ||--o{ appointment_status_log : history
  admission_appointment ||--o{ appointment_priority_log : history
  admission_appointment ||--o{ bed_reservation : reserves
  bed ||--o{ bed_reservation : reserved
  bed_reservation ||--o{ bed_reservation_day : days
  bed ||--o{ bed_occupancy : occupied
  patient ||--o{ bed_occupancy : stays
  bed ||--o{ bed_status_log : history
  patient ||--o{ inpatient_record : admitted
  inpatient_record ||--o{ discharge_plan : plans
  admission_appointment ||--o{ patient_contact_log : calls
  patient ||--o{ surgery_plan : coordinates
  sys_user ||--o{ sys_notification : receives
  sys_user ||--o{ sys_operation_log : acts
  sys_user ||--o{ sys_login_log : signs
  sys_user ||--o{ sys_backup_log : operates

  sys_user {
    bigint id
    string username
    string password_hash
    int session_version
    int must_change_password
  }
  patient {
    bigint id
    string patient_no
    string name
    string phone_enc
    string id_card_enc
  }
  admission_appointment {
    bigint id
    string appointment_no
    string status
    string priority
    date planned_admit_date
  }
  bed {
    bigint id
    string status
    int expected_discharge
    int version
  }
  bed_reservation_day {
    bigint bed_id
    date reserve_date
  }
```

业务行使用逻辑删除。入住、预留日期、日志和通知不使用逻辑删除：预留日期是排他技术表，日志只追加。有效入住在生成列上有唯一约束，保证一张床和一个患者同时只有一条有效入住。`bed_reservation_day` 的主键是床位加日期，保证同一天不能有两条预留。
