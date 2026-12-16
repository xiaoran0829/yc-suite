package com.huisong.oa.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * 电子签章摘要工具（纯函数，便于单测）。
 *
 * 只做两件事：① 计算 sha256 十六进制串；② 比对两个摘要是否一致。
 * 比对用 {@link MessageDigest#isEqual} 做定长比较（避免早退带来的时序差异），
 * 并统一 trim + 转小写，容忍大小写/前后空白的无害差异。
 *
 * @author 小林
 * @since 2026-10-07
 */
public final class SealHash {

    private SealHash() {
    }

    /** 计算字节数组的 sha256（小写十六进制，64 位）。 */
    public static String sha256Hex(byte[] data) {
        if (data == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] out = digest.digest(data);
            StringBuilder sb = new StringBuilder(out.length * 2);
            for (byte b : out) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            // JVM 必定自带 SHA-256，走到这里属环境异常
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /** 计算字符串（UTF-8）的 sha256。 */
    public static String sha256Hex(String text) {
        return text == null ? null : sha256Hex(text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 比对两个摘要是否一致。任一方为空（或空白）→ false。
     * 非空时按 trim + 小写归一后定长比较。
     */
    public static boolean matches(String expected, String provided) {
        String a = normalize(expected);
        String b = normalize(provided);
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }

    private static String normalize(String v) {
        if (v == null) {
            return null;
        }
        String t = v.trim();
        return t.isEmpty() ? null : t.toLowerCase(Locale.ROOT);
    }
}
