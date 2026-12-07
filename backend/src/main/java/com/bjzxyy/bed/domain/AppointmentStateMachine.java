package com.bjzxyy.bed.domain;

import com.bjzxyy.bed.common.BusinessException;

import java.util.Set;

public final class AppointmentStateMachine {
    public static final String SUBMIT = "SUBMIT";
    public static final String CANCEL = "CANCEL";
    public static final String APPROVE = "APPROVE";
    public static final String REJECT = "REJECT";
    public static final String SUPPLEMENT = "SUPPLEMENT";
    public static final String RESERVE = "RESERVE";
    public static final String RELEASE_BED = "RELEASE_BED";
    public static final String TO_NOTIFY = "TO_NOTIFY";
    public static final String NOTIFIED = "NOTIFIED";
    public static final String CONFIRM = "CONFIRM";
    public static final String ADMIT = "ADMIT";
    public static final String DELAY = "DELAY";
    public static final String MARK_OVERDUE = "MARK_OVERDUE";

    public static final String DRAFT = "DRAFT";
    public static final String PENDING_REVIEW = "PENDING_REVIEW";
    public static final String PENDING_SUPPLEMENT = "PENDING_SUPPLEMENT";
    public static final String PENDING_BED = "PENDING_BED";
    public static final String BED_RESERVED = "BED_RESERVED";
    public static final String PENDING_NOTIFY = "PENDING_NOTIFY";
    public static final String NOTIFIED_STATUS = "NOTIFIED";
    public static final String PATIENT_CONFIRMED = "PATIENT_CONFIRMED";
    public static final String ADMITTED = "ADMITTED";
    public static final String DELAYED = "DELAYED";
    public static final String OVERDUE = "OVERDUE";
    public static final String CANCELLED = "CANCELLED";
    public static final String REJECTED = "REJECTED";

    private static final Set<String> CANCELABLE = Set.of(
            DRAFT, PENDING_REVIEW, PENDING_SUPPLEMENT, PENDING_BED, BED_RESERVED,
            PENDING_NOTIFY, NOTIFIED_STATUS, PATIENT_CONFIRMED, DELAYED, OVERDUE);
    private static final Set<String> RESERVE_FROM = Set.of(PENDING_BED, DELAYED, OVERDUE);
    private static final Set<String> DELAY_FROM = Set.of(
            BED_RESERVED, PENDING_NOTIFY, NOTIFIED_STATUS, PATIENT_CONFIRMED, OVERDUE);
    private static final Set<String> OVERDUE_FROM = Set.of(
            BED_RESERVED, PENDING_NOTIFY, NOTIFIED_STATUS, PATIENT_CONFIRMED, DELAYED);
    private static final Set<String> ADMIT_FROM = Set.of(
            PENDING_BED, BED_RESERVED, PENDING_NOTIFY, NOTIFIED_STATUS, PATIENT_CONFIRMED, DELAYED, OVERDUE);
    private static final Set<String> ADMIT_CONFIRMED = Set.of(PATIENT_CONFIRMED, DELAYED, OVERDUE);

    private AppointmentStateMachine() {
    }

    public static String next(String from, String action, boolean reviewEnabled, boolean requireConfirm) {
        return switch (action) {
            case SUBMIT -> {
                if (!DRAFT.equals(from) && !PENDING_SUPPLEMENT.equals(from)) {
                    yield illegal(from, action);
                }
                yield reviewEnabled ? PENDING_REVIEW : PENDING_BED;
            }
            case APPROVE -> PENDING_REVIEW.equals(from) ? PENDING_BED : illegal(from, action);
            case REJECT -> PENDING_REVIEW.equals(from) ? REJECTED : illegal(from, action);
            case SUPPLEMENT -> PENDING_REVIEW.equals(from) ? PENDING_SUPPLEMENT : illegal(from, action);
            case RESERVE -> RESERVE_FROM.contains(from) ? BED_RESERVED : illegal(from, action);
            case RELEASE_BED -> CANCELABLE.contains(from) && !DRAFT.equals(from) && !PENDING_REVIEW.equals(from)
                    && !PENDING_SUPPLEMENT.equals(from) ? PENDING_BED : illegal(from, action);
            case TO_NOTIFY -> BED_RESERVED.equals(from) ? PENDING_NOTIFY : illegal(from, action);
            case NOTIFIED -> PENDING_NOTIFY.equals(from) ? NOTIFIED_STATUS : illegal(from, action);
            case CONFIRM -> NOTIFIED_STATUS.equals(from) ? PATIENT_CONFIRMED : illegal(from, action);
            case DELAY -> DELAY_FROM.contains(from) ? DELAYED : illegal(from, action);
            case MARK_OVERDUE -> OVERDUE_FROM.contains(from) ? OVERDUE : illegal(from, action);
            case ADMIT -> {
                Set<String> allowed = requireConfirm ? ADMIT_CONFIRMED : ADMIT_FROM;
                yield allowed.contains(from) ? ADMITTED : illegal(from, action);
            }
            case CANCEL -> CANCELABLE.contains(from) ? CANCELLED : illegal(from, action);
            default -> illegal(from, action);
        };
    }

    public static boolean terminal(String status) {
        return ADMITTED.equals(status) || CANCELLED.equals(status) || REJECTED.equals(status);
    }

    private static String illegal(String from, String action) {
        throw new BusinessException(409, "ILLEGAL_STATE", "当前状态 " + from + " 不能执行 " + action);
    }
}
