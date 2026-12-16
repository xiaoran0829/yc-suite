package com.huisong.system.license;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * 机器码：把「主机标识」压成 16 位可读指纹，用于 license 绑定服务器。
 *
 * <p>取值顺序：/etc/machine-id → 环境变量 HOSTNAME → 主机名。
 * 变化点说明：换机器、重装系统会变；同一台机器重启不变。这是 license 换绑的依据。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
public final class MachineCode {

    private MachineCode() {
    }

    /** 生成机器码，形如 3F2A-9C11-B7D0-4E58 */
    public static String current() {
        String seed = readMachineId();
        if (seed == null || seed.isBlank()) {
            seed = System.getenv().getOrDefault("HOSTNAME", "");
        }
        if (seed.isBlank()) {
            try {
                seed = java.net.InetAddress.getLocalHost().getHostName();
            } catch (Exception ignored) {
                seed = "unknown-host";
            }
        }
        return hash(seed.trim());
    }

    private static String readMachineId() {
        for (String p : new String[]{"/etc/machine-id", "/var/lib/dbus/machine-id"}) {
            try {
                Path path = Path.of(p);
                if (Files.exists(path)) {
                    String s = Files.readString(path, StandardCharsets.UTF_8).trim();
                    if (!s.isBlank()) {
                        return s;
                    }
                }
            } catch (IOException ignored) {
                // 换下一个来源
            }
        }
        return null;
    }

    private static String hash(String seed) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(seed.getBytes(StandardCharsets.UTF_8));
            String hex = HexFormat.of().formatHex(digest).substring(0, 16).toUpperCase();
            return hex.substring(0, 4) + "-" + hex.substring(4, 8) + "-"
                    + hex.substring(8, 12) + "-" + hex.substring(12, 16);
        } catch (Exception e) {
            throw new IllegalStateException("机器码生成失败", e);
        }
    }
}
