-- 心血管内科住院床位预约。业务数据不物理删除；审计与状态日志禁止 UPDATE/DELETE。

CREATE TABLE medical_group (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(32) NOT NULL,
  name VARCHAR(64) NOT NULL,
  specialty VARCHAR(32) NOT NULL,
  leader_user_id BIGINT NULL,
  enabled TINYINT NOT NULL DEFAULT 1,
  remark VARCHAR(200) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  active_code VARCHAR(32) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN code ELSE NULL END) STORED,
  UNIQUE KEY uk_group_code (active_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(64) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  real_name VARCHAR(64) NOT NULL,
  phone_enc VARCHAR(512) NULL,
  phone_hash CHAR(64) NULL,
  employee_no VARCHAR(32) NULL,
  medical_group_id BIGINT NULL,
  dept_name VARCHAR(64) NOT NULL DEFAULT '心血管内科',
  enabled TINYINT NOT NULL DEFAULT 1,
  must_change_password TINYINT NOT NULL DEFAULT 1,
  failed_attempts INT NOT NULL DEFAULT 0,
  locked_until DATETIME NULL,
  last_login_at DATETIME NULL,
  last_active_at DATETIME NULL,
  password_changed_at DATETIME NULL,
  session_version INT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  created_by BIGINT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_user_username (username),
  UNIQUE KEY uk_user_employee_no (employee_no),
  KEY idx_user_group (medical_group_id),
  CONSTRAINT fk_user_group FOREIGN KEY (medical_group_id) REFERENCES medical_group (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE medical_group
  ADD CONSTRAINT fk_group_leader FOREIGN KEY (leader_user_id) REFERENCES sys_user (id);

CREATE TABLE sys_role (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(32) NOT NULL,
  name VARCHAR(64) NOT NULL,
  description VARCHAR(200) NULL,
  built_in TINYINT NOT NULL DEFAULT 1,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_role_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_permission (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(64) NOT NULL,
  name VARCHAR(64) NOT NULL,
  module VARCHAR(32) NOT NULL,
  description VARCHAR(200) NULL,
  UNIQUE KEY uk_perm_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_user_role (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  role_id BIGINT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_role (user_id, role_id),
  CONSTRAINT fk_ur_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
  CONSTRAINT fk_ur_role FOREIGN KEY (role_id) REFERENCES sys_role (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_role_permission (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  role_id BIGINT NOT NULL,
  permission_id BIGINT NOT NULL,
  UNIQUE KEY uk_role_perm (role_id, permission_id),
  CONSTRAINT fk_rp_role FOREIGN KEY (role_id) REFERENCES sys_role (id),
  CONSTRAINT fk_rp_perm FOREIGN KEY (permission_id) REFERENCES sys_permission (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_config (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  config_key VARCHAR(100) NOT NULL,
  config_value VARCHAR(500) NOT NULL,
  value_type VARCHAR(16) NOT NULL DEFAULT 'string',
  description VARCHAR(200) NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  updated_by BIGINT NULL,
  UNIQUE KEY uk_config_key (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_dict (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  dict_type VARCHAR(64) NOT NULL,
  dict_code VARCHAR(64) NOT NULL,
  dict_label VARCHAR(100) NOT NULL,
  sort_no INT NOT NULL DEFAULT 0,
  enabled TINYINT NOT NULL DEFAULT 1,
  extra_json VARCHAR(500) NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  active_key VARCHAR(140) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN CONCAT(dict_type, '#', dict_code) ELSE NULL END) STORED,
  UNIQUE KEY uk_dict (active_key),
  KEY idx_dict_type (dict_type, sort_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE ward (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(32) NOT NULL,
  name VARCHAR(64) NOT NULL,
  building VARCHAR(64) NULL,
  floor_no VARCHAR(16) NULL,
  sort_no INT NOT NULL DEFAULT 0,
  enabled TINYINT NOT NULL DEFAULT 1,
  remark VARCHAR(200) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  active_code VARCHAR(32) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN code ELSE NULL END) STORED,
  UNIQUE KEY uk_ward_code (active_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE room (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  ward_id BIGINT NOT NULL,
  code VARCHAR(32) NOT NULL,
  name VARCHAR(64) NOT NULL,
  gender_limit VARCHAR(8) NULL,
  sort_no INT NOT NULL DEFAULT 0,
  enabled TINYINT NOT NULL DEFAULT 1,
  remark VARCHAR(200) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  created_by BIGINT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  active_code VARCHAR(80) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN CONCAT(ward_id, '#', code) ELSE NULL END) STORED,
  UNIQUE KEY uk_room_code (active_code),
  KEY idx_room_ward (ward_id),
  CONSTRAINT fk_room_ward FOREIGN KEY (ward_id) REFERENCES ward (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE bed (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  ward_id BIGINT NOT NULL,
  room_id BIGINT NOT NULL,
  bed_no VARCHAR(16) NOT NULL,
  code VARCHAR(32) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'FREE',
  expected_discharge TINYINT NOT NULL DEFAULT 0,
  current_patient_id BIGINT NULL,
  current_occupancy_id BIGINT NULL,
  current_reservation_id BIGINT NULL,
  version INT NOT NULL DEFAULT 0,
  enabled TINYINT NOT NULL DEFAULT 1,
  remark VARCHAR(200) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  active_code VARCHAR(64) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN code ELSE NULL END) STORED,
  active_room_bed VARCHAR(64) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN CONCAT(room_id, '#', bed_no) ELSE NULL END) STORED,
  UNIQUE KEY uk_bed_code (active_code),
  UNIQUE KEY uk_bed_room_no (active_room_bed),
  KEY idx_bed_ward_status (ward_id, status),
  CONSTRAINT fk_bed_ward FOREIGN KEY (ward_id) REFERENCES ward (id),
  CONSTRAINT fk_bed_room FOREIGN KEY (room_id) REFERENCES room (id),
  CONSTRAINT chk_bed_status CHECK (status IN ('FREE', 'OCCUPIED', 'RESERVED', 'CLEANING', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE patient (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  patient_no VARCHAR(32) NOT NULL,
  name VARCHAR(64) NOT NULL,
  gender VARCHAR(8) NULL,
  birth_date DATE NULL,
  phone_enc VARCHAR(512) NULL,
  phone_hash CHAR(64) NULL,
  id_card_enc VARCHAR(512) NULL,
  id_card_hash CHAR(64) NULL,
  address_enc VARCHAR(1024) NULL,
  his_patient_id VARCHAR(64) NULL,
  remark VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_patient_no (patient_no),
  KEY idx_patient_phone_hash (phone_hash),
  KEY idx_patient_id_card_hash (id_card_hash),
  KEY idx_patient_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE admission_appointment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  appointment_no VARCHAR(32) NOT NULL,
  patient_id BIGINT NOT NULL,
  purpose_code VARCHAR(64) NOT NULL,
  purpose_category VARCHAR(32) NOT NULL,
  priority VARCHAR(16) NOT NULL,
  critical_flag TINYINT NOT NULL DEFAULT 0,
  status VARCHAR(32) NOT NULL,
  source VARCHAR(16) NOT NULL DEFAULT 'OUTPATIENT',
  outpatient_doctor_id BIGINT NULL,
  inpatient_doctor_id BIGINT NULL,
  medical_group_id BIGINT NULL,
  planned_admit_date DATE NULL,
  planned_days INT NULL,
  diagnosis_enc VARCHAR(2000) NULL,
  summary_enc VARCHAR(2000) NULL,
  supplement_note VARCHAR(1000) NULL,
  reject_reason VARCHAR(500) NULL,
  cancel_reason VARCHAR(500) NULL,
  delay_reason VARCHAR(500) NULL,
  ward_preference_id BIGINT NULL,
  contact_phone_enc VARCHAR(512) NULL,
  contact_phone_hash CHAR(64) NULL,
  review_required TINYINT NOT NULL DEFAULT 1,
  duplicate_ack TINYINT NOT NULL DEFAULT 0,
  submitted_at DATETIME NULL,
  reviewed_at DATETIME NULL,
  reviewed_by BIGINT NULL,
  version INT NOT NULL DEFAULT 0,
  his_visit_id VARCHAR(64) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_appointment_no (appointment_no),
  KEY idx_appt_patient_status (patient_id, status),
  KEY idx_appt_status_date (status, planned_admit_date),
  KEY idx_appt_created_by (created_by),
  KEY idx_appt_category (purpose_category, planned_admit_date),
  CONSTRAINT fk_appt_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
  CONSTRAINT chk_appt_priority CHECK (priority IN ('URGENT', 'PRIORITY', 'NORMAL', 'ELECTIVE')),
  CONSTRAINT chk_appt_status CHECK (status IN (
    'DRAFT', 'PENDING_REVIEW', 'PENDING_SUPPLEMENT', 'PENDING_BED', 'BED_RESERVED',
    'PENDING_NOTIFY', 'NOTIFIED', 'PATIENT_CONFIRMED', 'ADMITTED', 'DELAYED',
    'OVERDUE', 'CANCELLED', 'REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE appointment_status_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  appointment_id BIGINT NOT NULL,
  from_status VARCHAR(32) NULL,
  to_status VARCHAR(32) NOT NULL,
  action VARCHAR(32) NOT NULL,
  reason VARCHAR(500) NULL,
  operator_id BIGINT NULL,
  operator_name VARCHAR(64) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_status_log_appt (appointment_id, created_at),
  CONSTRAINT fk_status_log_appt FOREIGN KEY (appointment_id) REFERENCES admission_appointment (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE appointment_priority_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  appointment_id BIGINT NOT NULL,
  from_priority VARCHAR(16) NOT NULL,
  to_priority VARCHAR(16) NOT NULL,
  reason VARCHAR(500) NOT NULL,
  operator_id BIGINT NULL,
  operator_name VARCHAR(64) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_pri_log_appt (appointment_id, created_at),
  CONSTRAINT fk_pri_log_appt FOREIGN KEY (appointment_id) REFERENCES admission_appointment (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE bed_reservation (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  bed_id BIGINT NOT NULL,
  appointment_id BIGINT NOT NULL,
  patient_id BIGINT NOT NULL,
  start_date DATE NOT NULL,
  end_date DATE NOT NULL,
  status VARCHAR(16) NOT NULL,
  overdue_reminded TINYINT NOT NULL DEFAULT 0,
  last_reminded_at DATETIME NULL,
  release_reason VARCHAR(500) NULL,
  released_at DATETIME NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  active_patient_key BIGINT GENERATED ALWAYS AS (
    CASE WHEN status = 'ACTIVE' AND deleted = 0 THEN patient_id ELSE NULL END
  ) STORED,
  UNIQUE KEY uk_resv_active_patient (active_patient_key),
  KEY idx_resv_bed (bed_id, status, start_date, end_date),
  KEY idx_resv_appt (appointment_id),
  CONSTRAINT fk_resv_bed FOREIGN KEY (bed_id) REFERENCES bed (id),
  CONSTRAINT fk_resv_appt FOREIGN KEY (appointment_id) REFERENCES admission_appointment (id),
  CONSTRAINT fk_resv_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
  CONSTRAINT chk_resv_status CHECK (status IN ('ACTIVE', 'RELEASED', 'CONVERTED')),
  CONSTRAINT chk_resv_dates CHECK (end_date >= start_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE bed_reservation_day (
  bed_id BIGINT NOT NULL,
  reserve_date DATE NOT NULL,
  reservation_id BIGINT NOT NULL,
  PRIMARY KEY (bed_id, reserve_date),
  KEY idx_resv_day_resv (reservation_id),
  CONSTRAINT fk_resv_day_bed FOREIGN KEY (bed_id) REFERENCES bed (id),
  CONSTRAINT fk_resv_day_resv FOREIGN KEY (reservation_id) REFERENCES bed_reservation (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE bed_occupancy (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  bed_id BIGINT NOT NULL,
  patient_id BIGINT NOT NULL,
  appointment_id BIGINT NULL,
  start_at DATETIME NOT NULL,
  end_at DATETIME NULL,
  status VARCHAR(16) NOT NULL,
  created_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  active_bed_key BIGINT GENERATED ALWAYS AS (
    CASE WHEN status = 'ACTIVE' AND end_at IS NULL THEN bed_id ELSE NULL END
  ) STORED,
  active_patient_key BIGINT GENERATED ALWAYS AS (
    CASE WHEN status = 'ACTIVE' AND end_at IS NULL THEN patient_id ELSE NULL END
  ) STORED,
  UNIQUE KEY uk_occ_active_bed (active_bed_key),
  UNIQUE KEY uk_occ_active_patient (active_patient_key),
  KEY idx_occ_bed (bed_id, status),
  KEY idx_occ_patient (patient_id, status),
  CONSTRAINT fk_occ_bed FOREIGN KEY (bed_id) REFERENCES bed (id),
  CONSTRAINT fk_occ_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
  CONSTRAINT fk_occ_appt FOREIGN KEY (appointment_id) REFERENCES admission_appointment (id),
  CONSTRAINT chk_occ_status CHECK (status IN ('ACTIVE', 'ENDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE bed_status_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  bed_id BIGINT NOT NULL,
  from_status VARCHAR(32) NULL,
  to_status VARCHAR(32) NOT NULL,
  overlay_flag TINYINT NOT NULL DEFAULT 0,
  reason VARCHAR(500) NULL,
  operator_id BIGINT NULL,
  ref_type VARCHAR(32) NULL,
  ref_id BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_bed_log_bed (bed_id, created_at),
  CONSTRAINT fk_bed_log_bed FOREIGN KEY (bed_id) REFERENCES bed (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE inpatient_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  patient_id BIGINT NOT NULL,
  appointment_id BIGINT NULL,
  occupancy_id BIGINT NULL,
  bed_id BIGINT NOT NULL,
  ward_id BIGINT NOT NULL,
  admit_at DATETIME NOT NULL,
  discharge_at DATETIME NULL,
  attending_doctor_id BIGINT NULL,
  nurse_id BIGINT NULL,
  medical_group_id BIGINT NULL,
  status VARCHAR(16) NOT NULL,
  diagnosis_enc VARCHAR(2000) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  active_patient_key BIGINT GENERATED ALWAYS AS (
    CASE WHEN status = 'IN_HOSPITAL' AND deleted = 0 THEN patient_id ELSE NULL END
  ) STORED,
  UNIQUE KEY uk_inpatient_active_patient (active_patient_key),
  KEY idx_inpatient_bed (bed_id, status),
  CONSTRAINT fk_inpatient_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
  CONSTRAINT fk_inpatient_appt FOREIGN KEY (appointment_id) REFERENCES admission_appointment (id),
  CONSTRAINT fk_inpatient_occ FOREIGN KEY (occupancy_id) REFERENCES bed_occupancy (id),
  CONSTRAINT fk_inpatient_bed FOREIGN KEY (bed_id) REFERENCES bed (id),
  CONSTRAINT fk_inpatient_ward FOREIGN KEY (ward_id) REFERENCES ward (id),
  CONSTRAINT chk_inpatient_status CHECK (status IN ('IN_HOSPITAL', 'DISCHARGED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE discharge_plan (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  inpatient_record_id BIGINT NOT NULL,
  bed_id BIGINT NOT NULL,
  patient_id BIGINT NOT NULL,
  expected_date DATE NOT NULL,
  previous_date DATE NULL,
  status VARCHAR(16) NOT NULL,
  note VARCHAR(500) NULL,
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_discharge_bed (bed_id, status),
  CONSTRAINT fk_discharge_inpatient FOREIGN KEY (inpatient_record_id) REFERENCES inpatient_record (id),
  CONSTRAINT fk_discharge_bed FOREIGN KEY (bed_id) REFERENCES bed (id),
  CONSTRAINT chk_discharge_status CHECK (status IN ('PLANNED', 'CHANGED', 'COMPLETED', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE patient_contact_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  appointment_id BIGINT NOT NULL,
  patient_id BIGINT NOT NULL,
  contact_at DATETIME NOT NULL,
  method VARCHAR(16) NOT NULL DEFAULT 'PHONE',
  result VARCHAR(32) NOT NULL,
  content_enc VARCHAR(2000) NULL,
  operator_id BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_contact_appt (appointment_id, contact_at),
  CONSTRAINT fk_contact_appt FOREIGN KEY (appointment_id) REFERENCES admission_appointment (id),
  CONSTRAINT fk_contact_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
  CONSTRAINT chk_contact_method CHECK (method = 'PHONE'),
  CONSTRAINT chk_contact_result CHECK (result IN ('CONNECTED', 'NO_ANSWER', 'CONFIRMED', 'DELAYED', 'REFUSED', 'WRONG_NUMBER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE surgery_plan (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  appointment_id BIGINT NULL,
  patient_id BIGINT NOT NULL,
  plan_date DATE NOT NULL,
  procedure_code VARCHAR(64) NULL,
  procedure_name VARCHAR(128) NOT NULL,
  category VARCHAR(32) NULL,
  note VARCHAR(500) NULL,
  coordination_only TINYINT NOT NULL DEFAULT 1,
  status VARCHAR(16) NOT NULL DEFAULT 'PLANNED',
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  KEY idx_surgery_date (plan_date, status),
  KEY idx_surgery_appt (appointment_id),
  CONSTRAINT fk_surgery_appt FOREIGN KEY (appointment_id) REFERENCES admission_appointment (id),
  CONSTRAINT fk_surgery_patient FOREIGN KEY (patient_id) REFERENCES patient (id),
  CONSTRAINT chk_surgery_coord CHECK (coordination_only = 1),
  CONSTRAINT chk_surgery_status CHECK (status IN ('PLANNED', 'COMPLETED', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_notification (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  title VARCHAR(200) NOT NULL,
  content VARCHAR(1000) NOT NULL,
  category VARCHAR(16) NOT NULL,
  biz_type VARCHAR(32) NULL,
  biz_id BIGINT NULL,
  todo_status VARCHAR(16) NOT NULL DEFAULT 'NA',
  read_flag TINYINT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  read_at DATETIME NULL,
  KEY idx_notice_user (user_id, read_flag, created_at),
  CONSTRAINT fk_notice_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
  CONSTRAINT chk_notice_cat CHECK (category IN ('MESSAGE', 'TODO', 'ALERT')),
  CONSTRAINT chk_notice_todo CHECK (todo_status IN ('NA', 'PENDING', 'DONE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_operation_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NULL,
  username VARCHAR(64) NULL,
  module VARCHAR(64) NOT NULL,
  action VARCHAR(64) NOT NULL,
  biz_type VARCHAR(32) NULL,
  biz_id BIGINT NULL,
  request_uri VARCHAR(200) NULL,
  ip VARCHAR(64) NULL,
  detail VARCHAR(1000) NULL,
  success TINYINT NOT NULL DEFAULT 1,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_op_created (created_at),
  KEY idx_op_user (user_id, created_at),
  KEY idx_op_biz (biz_type, biz_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_login_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(64) NOT NULL,
  user_id BIGINT NULL,
  success TINYINT NOT NULL,
  ip VARCHAR(64) NULL,
  message VARCHAR(200) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_login_user_time (username, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_backup_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  backup_type VARCHAR(16) NOT NULL,
  action VARCHAR(16) NOT NULL,
  file_name VARCHAR(255) NULL,
  file_path VARCHAR(500) NULL,
  checksum CHAR(64) NULL,
  encrypted TINYINT NOT NULL DEFAULT 1,
  status VARCHAR(16) NOT NULL,
  message VARCHAR(1000) NULL,
  operator_id BIGINT NULL,
  started_at DATETIME NOT NULL,
  finished_at DATETIME NULL,
  size_bytes BIGINT NULL,
  confirm_text_ok TINYINT NOT NULL DEFAULT 0,
  KEY idx_backup_started (started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TRIGGER trg_op_log_upd BEFORE UPDATE ON sys_operation_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
CREATE TRIGGER trg_op_log_del BEFORE DELETE ON sys_operation_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
CREATE TRIGGER trg_login_log_upd BEFORE UPDATE ON sys_login_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
CREATE TRIGGER trg_login_log_del BEFORE DELETE ON sys_login_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
CREATE TRIGGER trg_backup_log_upd BEFORE UPDATE ON sys_backup_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
CREATE TRIGGER trg_backup_log_del BEFORE DELETE ON sys_backup_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
CREATE TRIGGER trg_appt_status_upd BEFORE UPDATE ON appointment_status_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
CREATE TRIGGER trg_appt_status_del BEFORE DELETE ON appointment_status_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
CREATE TRIGGER trg_appt_pri_upd BEFORE UPDATE ON appointment_priority_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
CREATE TRIGGER trg_appt_pri_del BEFORE DELETE ON appointment_priority_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
CREATE TRIGGER trg_bed_status_upd BEFORE UPDATE ON bed_status_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
CREATE TRIGGER trg_bed_status_del BEFORE DELETE ON bed_status_log
FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'append-only';
