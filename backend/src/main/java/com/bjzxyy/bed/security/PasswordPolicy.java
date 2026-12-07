package com.bjzxyy.bed.security;

import com.bjzxyy.bed.common.BusinessException;

public final class PasswordPolicy {
    private PasswordPolicy() {
    }

    public static void check(String raw, int minLength) {
        int min = Math.max(minLength, 8);
        if (raw == null || raw.length() < min || raw.length() > 64) {
            throw new BusinessException(400, "WEAK_PASSWORD", "密码长度须为 " + min + " 到 64 位");
        }
        if (!raw.chars().anyMatch(Character::isUpperCase)
                || !raw.chars().anyMatch(Character::isLowerCase)
                || !raw.chars().anyMatch(Character::isDigit)) {
            throw new BusinessException(400, "WEAK_PASSWORD", "密码须同时包含大写字母、小写字母和数字");
        }
    }
}
