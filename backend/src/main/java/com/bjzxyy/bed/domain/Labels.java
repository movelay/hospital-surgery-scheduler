package com.bjzxyy.bed.domain;

public final class Labels {
    private Labels() {
    }

    public static String status(String code) {
        if (code == null) {
            return "";
        }
        return switch (code) {
            case "DRAFT" -> "草稿";
            case "PENDING_REVIEW" -> "待审核";
            case "PENDING_SUPPLEMENT" -> "待补充资料";
            case "PENDING_BED" -> "待分配床位";
            case "BED_RESERVED" -> "已预留床位";
            case "PENDING_NOTIFY" -> "待通知";
            case "NOTIFIED" -> "已通知";
            case "PATIENT_CONFIRMED" -> "患者已确认";
            case "ADMITTED" -> "已入院";
            case "DELAYED" -> "延期入院";
            case "OVERDUE" -> "超期未入院";
            case "CANCELLED" -> "已取消";
            case "REJECTED" -> "审核未通过";
            default -> code;
        };
    }

    public static String priority(String code) {
        if (code == null) {
            return "";
        }
        return switch (code) {
            case "URGENT" -> "紧急";
            case "PRIORITY" -> "优先";
            case "NORMAL" -> "普通";
            case "ELECTIVE" -> "择期";
            default -> code;
        };
    }

    public static String bed(String code) {
        if (code == null) {
            return "";
        }
        return switch (code) {
            case "FREE" -> "空闲";
            case "OCCUPIED" -> "在院";
            case "EXPECTED_DISCHARGE" -> "预计出院";
            case "RESERVED" -> "已预留";
            case "CLEANING" -> "待清洁";
            case "DISABLED" -> "停用";
            default -> code;
        };
    }

    public static String displayStatus(String base, Integer overlay) {
        if ("OCCUPIED".equals(base) && overlay != null && overlay == 1) {
            return "EXPECTED_DISCHARGE";
        }
        return base == null ? "FREE" : base;
    }
}
