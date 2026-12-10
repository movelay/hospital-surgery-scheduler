package com.bjzxyy.bed.crypto;

public final class Masking {
    private Masking() {
    }

    public static String name(String name) {
        if (name == null || name.isBlank()) {
            return "";
        }
        String value = name.trim();
        if (value.length() == 1) {
            return value + "*";
        }
        return value.charAt(0) + "*".repeat(value.length() - 1);
    }

    public static String phone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "****";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    public static String idCard(String idCard) {
        if (idCard == null || idCard.length() < 8) {
            return "****";
        }
        return idCard.substring(0, 3) + "*".repeat(Math.max(4, idCard.length() - 7)) + idCard.substring(idCard.length() - 4);
    }
}
