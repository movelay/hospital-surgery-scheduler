package com.bjzxyy.bed.crypto;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public class FieldCrypto {
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private final SecretKeySpec fieldKey;
    private final byte[] hashKey;
    private final SecretKeySpec backupKey;
    private final SecureRandom random = new SecureRandom();

    public FieldCrypto(String fieldKeyBase64, String hashKey, String backupKeyBase64) {
        this.fieldKey = new SecretKeySpec(decode32(fieldKeyBase64), "AES");
        if (hashKey == null || hashKey.length() < 16) {
            throw new IllegalStateException("HASH_KEY 至少 16 位");
        }
        this.hashKey = hashKey.getBytes(StandardCharsets.UTF_8);
        this.backupKey = new SecretKeySpec(decode32(backupKeyBase64), "AES");
    }

    public String encrypt(String plain) {
        if (plain == null || plain.isBlank()) {
            return null;
        }
        return Base64.getEncoder().encodeToString(seal(fieldKey, plain.getBytes(StandardCharsets.UTF_8)));
    }

    public String decrypt(String cipherText) {
        if (cipherText == null || cipherText.isBlank()) {
            return null;
        }
        byte[] plain = open(fieldKey, Base64.getDecoder().decode(cipherText));
        return new String(plain, StandardCharsets.UTF_8);
    }

    public byte[] sealBackup(byte[] plain) {
        return seal(backupKey, plain);
    }

    public byte[] openBackup(byte[] sealed) {
        return open(backupKey, sealed);
    }

    public String hash(String normalized) {
        if (normalized == null || normalized.isBlank()) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hashKey, "HmacSHA256"));
            byte[] out = mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8));
            return hex(out);
        } catch (Exception ex) {
            throw new IllegalStateException("哈希失败", ex);
        }
    }

    public static String sha256(byte[] data) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    public static String digits(String raw) {
        if (raw == null) {
            return null;
        }
        String digits = raw.replaceAll("\\D", "");
        return digits.isBlank() ? null : digits;
    }

    public static String idCard(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.replaceAll("\\s+", "").toUpperCase();
        return value.isBlank() ? null : value;
    }

    private byte[] seal(SecretKeySpec key, byte[] plain) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain);
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + encrypted.length);
            buffer.put(iv);
            buffer.put(encrypted);
            return buffer.array();
        } catch (Exception ex) {
            throw new IllegalStateException("加密失败", ex);
        }
    }

    private byte[] open(SecretKeySpec key, byte[] sealed) {
        try {
            ByteBuffer buffer = ByteBuffer.wrap(sealed);
            byte[] iv = new byte[IV_LENGTH];
            buffer.get(iv);
            byte[] encrypted = new byte[buffer.remaining()];
            buffer.get(encrypted);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(encrypted);
        } catch (Exception ex) {
            throw new IllegalStateException("解密失败", ex);
        }
    }

    private static byte[] decode32(String base64) {
        if (base64 == null || base64.isBlank()) {
            throw new IllegalStateException("缺少加密密钥");
        }
        byte[] raw = Base64.getDecoder().decode(base64.trim());
        if (raw.length != 32) {
            throw new IllegalStateException("加密密钥必须是 32 字节的 Base64");
        }
        return raw;
    }

    private static String hex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            builder.append(String.format("%02x", b));
        }
        return builder.toString();
    }
}
