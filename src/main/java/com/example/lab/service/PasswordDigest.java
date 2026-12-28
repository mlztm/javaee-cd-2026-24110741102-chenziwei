package com.example.lab.service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;

/**
 * 口令摘要。
 *
 * 新口令使用 PBKDF2-HMAC-SHA256 + 每账号独立随机盐（16 字节），迭代 120000 次，输出 256 位摘要，
 * 库中存十六进制字符串，盐单独存放在 password_salt 列。
 * 旧数据（password_salt 为 NULL）是历史无盐 SHA-256 摘要，登录成功后由 AuthService 自动升级为新格式。
 * 摘要比对使用 MessageDigest.isEqual，避免逐字节提前返回造成的时间差。
 */
public final class PasswordDigest {

    /** 新摘要算法；JDK 8 自带，不引入第三方依赖。 */
    public static final String PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256";
    /** 迭代次数：兼顾抗暴力破解与登录耗时（演示机上约几十毫秒）。 */
    public static final int PBKDF2_ITERATIONS = 120000;
    /** 盐长度（字节），十六进制表示 32 个字符，对应 password_salt VARCHAR(32)。 */
    public static final int SALT_BYTES = 16;
    /** 派生密钥长度（位），十六进制表示 64 个字符，对应 password_hash CHAR(64)。 */
    public static final int KEY_BITS = 256;

    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordDigest() {
    }

    /** 旧版无盐 SHA-256 摘要，仅用于校验历史数据与兼容旧库，新口令不再使用。 */
    public static String sha256Hex(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return toHex(md.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("缺少 SHA-256 算法", e);
        }
    }

    /** 生成新的随机盐（16 字节 → 32 位十六进制）。 */
    public static String newSalt() {
        byte[] bytes = new byte[SALT_BYTES];
        RANDOM.nextBytes(bytes);
        return toHex(bytes);
    }

    /** 用给定盐计算 PBKDF2-HMAC-SHA256 摘要（256 位 → 64 位十六进制）。 */
    public static String pbkdf2Hex(String raw, String saltHex) {
        PBEKeySpec spec = new PBEKeySpec(raw.toCharArray(), fromHex(saltHex), PBKDF2_ITERATIONS, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM);
            return toHex(factory.generateSecret(spec).getEncoded());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("当前 Java 运行环境不支持 " + PBKDF2_ALGORITHM, e);
        } catch (InvalidKeySpecException e) {
            throw new IllegalStateException("口令摘要计算失败", e);
        } finally {
            spec.clearPassword();
        }
    }

    /** 盐为空的旧数据走无盐 SHA-256，否则走 PBKDF2。 */
    public static boolean matches(String raw, String expectedHash, String saltHex) {
        if (raw == null || expectedHash == null) {
            return false;
        }
        String actual = needsUpgrade(saltHex) ? sha256Hex(raw) : pbkdf2Hex(raw, saltHex.trim());
        return MessageDigest.isEqual(actual.getBytes(StandardCharsets.UTF_8),
                expectedHash.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    /** 两参重载：盐为空，等价于旧版无盐 SHA-256 比对。 */
    public static boolean matches(String raw, String expectedHash) {
        return matches(raw, expectedHash, null);
    }

    /** password_salt 为空说明是旧版无盐摘要，登录成功后应自动升级为加盐摘要。 */
    public static boolean needsUpgrade(String saltHex) {
        return saltHex == null || saltHex.trim().isEmpty();
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            String hex = Integer.toHexString(b & 0xFF);
            if (hex.length() == 1) {
                sb.append('0');
            }
            sb.append(hex);
        }
        return sb.toString();
    }

    private static byte[] fromHex(String hex) {
        if (hex == null) {
            throw new IllegalArgumentException("盐不能为空");
        }
        String s = hex.trim();
        if (s.length() % 2 != 0) {
            throw new IllegalArgumentException("十六进制字符串长度必须为偶数");
        }
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }
}
