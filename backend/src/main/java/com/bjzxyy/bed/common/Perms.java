package com.bjzxyy.bed.common;

public final class Perms {
    private Perms() {
    }

    public static final String APPOINTMENT_CREATE = "appointment:create";
    public static final String APPOINTMENT_UPDATE = "appointment:update";
    public static final String APPOINTMENT_SUBMIT = "appointment:submit";
    public static final String APPOINTMENT_CANCEL = "appointment:cancel";
    public static final String APPOINTMENT_QUERY = "appointment:query";
    public static final String APPOINTMENT_QUERY_ALL = "appointment:query:all";
    public static final String APPOINTMENT_REVIEW = "appointment:review";
    public static final String APPOINTMENT_PRIORITY = "appointment:priority";
    public static final String APPOINTMENT_RESCHEDULE = "appointment:reschedule";
    public static final String PATIENT_EDIT = "patient:edit";
    public static final String PATIENT_CLINICAL_READ = "patient:clinical:read";
    public static final String PATIENT_SENSITIVE_VIEW = "patient:sensitive:view";
    public static final String BED_VIEW = "bed:view";
    public static final String BED_BOARD_PUBLIC = "bed:board:public";
    public static final String BED_ASSIGN = "bed:assign";
    public static final String BED_RELEASE = "bed:release";
    public static final String BED_TRANSFER = "bed:transfer";
    public static final String BED_DISCHARGE = "bed:discharge";
    public static final String BED_CLEAN = "bed:clean";
    public static final String BED_DISABLE = "bed:disable";
    public static final String BED_CONFIG = "bed:config";
    public static final String CONTACT_RECORD = "contact:record";
    public static final String CONTACT_WORKLIST = "contact:worklist";
    public static final String SURGERY_VIEW = "surgery:view";
    public static final String SURGERY_EDIT = "surgery:edit";
    public static final String NOTIFY_VIEW = "notify:view";
    public static final String STATS_VIEW = "stats:view";
    public static final String STATS_EXPORT = "stats:export";
    public static final String AUDIT_VIEW = "audit:view";
    public static final String USER_MANAGE = "user:manage";
    public static final String ROLE_MANAGE = "role:manage";
    public static final String CONFIG_MANAGE = "config:manage";
    public static final String DICT_MANAGE = "dict:manage";
    public static final String GROUP_MANAGE = "group:manage";
    public static final String BACKUP_VIEW = "backup:view";
    public static final String BACKUP_CREATE = "backup:create";
    public static final String BACKUP_RESTORE = "backup:restore";
    public static final String HIS_VIEW = "his:view";

    public static final String EMERGENCY_HINT = "急危重症请走急诊流程，本系统不自动决定收治顺序";
    public static final String HIS_MANUAL_HINT = "床位由人工维护，可能与 HIS 存在时间差";
}
