package com.huisong.system.support;

/**
 * 运维台·纯逻辑换算工具（无副作用，便于单测）。
 *
 * @author 技术主管
 * @since 2026-10-07
 */
public final class OpsMetrics {

    private OpsMetrics() {
    }

    /**
     * 字节转 MB（向下取整，负数归 0）。
     */
    public static long toMb(long bytes) {
        if (bytes <= 0) {
            return 0L;
        }
        return bytes / (1024L * 1024L);
    }

    /**
     * 毫秒时长转人类可读文案，如 {@code 1天2小时3分4秒}。
     * 小于 1 秒时返回 {@code 0秒}；负数按 0 处理。
     */
    public static String formatUptime(long millis) {
        if (millis <= 0) {
            return "0秒";
        }
        long totalSeconds = millis / 1000L;
        long days = totalSeconds / 86400L;
        long hours = (totalSeconds % 86400L) / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;

        StringBuilder sb = new StringBuilder();
        if (days > 0) {
            sb.append(days).append('天');
        }
        if (days > 0 || hours > 0) {
            sb.append(hours).append('时');
        }
        if (days > 0 || hours > 0 || minutes > 0) {
            sb.append(minutes).append('分');
        }
        sb.append(seconds).append('秒');
        return sb.toString();
    }
}
