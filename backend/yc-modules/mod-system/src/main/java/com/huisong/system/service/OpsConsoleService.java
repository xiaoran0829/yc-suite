package com.huisong.system.service;

import com.huisong.system.dto.OpsDbStats;
import com.huisong.system.dto.OpsOverview;
import com.huisong.system.support.OpsLogTailReader;
import com.huisong.system.support.OpsMetrics;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.RuntimeMXBean;
import java.lang.management.ThreadMXBean;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 运维台·只读健康数据服务。
 *
 * 硬约束：**全只读**——JVM 指标取自 {@link ManagementFactory}，库统计只做 SELECT COUNT，
 * 日志只读尾部；不做任何写库 / DDL / systemctl 调用。
 *
 * @author 技术主管
 * @since 2026-10-07
 */
@Service
public class OpsConsoleService {

    /** 默认日志路径；读不到由返回文案降级提示，不影响接口。 */
    static final String DEFAULT_LOG_PATH = "/var/log/yc-suite/api.log";

    /** 尾部行数。 */
    static final int LOG_TAIL_LINES = 50;

    private static final DateTimeFormatter START_TIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private final JdbcTemplate jdbcTemplate;

    public OpsConsoleService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * JVM 健康总览 + 日志尾部（只读）。
     */
    public OpsOverview overview() {
        RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();
        MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();

        long uptimeMillis = runtime.getUptime();
        long heapUsed = memory.getHeapMemoryUsage().getUsed();
        long heapMax = memory.getHeapMemoryUsage().getMax();

        OpsOverview overview = new OpsOverview();
        overview.setUptimeMillis(uptimeMillis);
        overview.setUptimeText(OpsMetrics.formatUptime(uptimeMillis));
        overview.setStartTime(START_TIME_FMT.format(Instant.ofEpochMilli(runtime.getStartTime())));
        overview.setHeapUsedMb(OpsMetrics.toMb(heapUsed));
        overview.setHeapMaxMb(heapMax > 0 ? OpsMetrics.toMb(heapMax) : -1L);
        overview.setThreadCount(threads.getThreadCount());
        overview.setPeakThreadCount(threads.getPeakThreadCount());
        overview.setAvailableProcessors(Runtime.getRuntime().availableProcessors());
        overview.setJavaVersion(System.getProperty("java.version"));

        // 主机资源：磁盘用 Java File API，内存/负载读 /proc（Linux），读不到就留 0
        fillHostMetrics(overview);

        Path logPath = Paths.get(DEFAULT_LOG_PATH);
        overview.setLogPath(logPath.toString());
        overview.setLogTail(OpsLogTailReader.tail(logPath, LOG_TAIL_LINES));
        return overview;
    }

    /**
     * 主机资源指标（磁盘 / 内存 / 负载）。
     *
     * <p>不调 df/free 命令（要起进程、有注入风险），直接用 Java API 与 /proc；
     * 读不到就保持 0，前端显示「-」，不抛异常影响整个运维台。</p>
     */
    private void fillHostMetrics(OpsOverview o) {
        try {
            java.io.File root = new java.io.File("/");
            double totalGb = root.getTotalSpace() / 1024.0 / 1024 / 1024;
            double freeGb = root.getUsableSpace() / 1024.0 / 1024 / 1024;
            double usedGb = totalGb - freeGb;
            o.setDiskTotalGb(round1(totalGb));
            o.setDiskUsedGb(round1(usedGb));
            o.setDiskUsedPct(totalGb > 0 ? round1(usedGb / totalGb * 100) : 0);
        } catch (Exception ignored) {
            // 非 Linux 或权限不足，留 0
        }

        try {
            java.util.Map<String, Long> mem = readMemInfo();
            long totalKb = mem.getOrDefault("MemTotal", 0L);
            long availKb = mem.getOrDefault("MemAvailable", mem.getOrDefault("MemFree", 0L));
            long usedKb = Math.max(0, totalKb - availKb);
            o.setMemTotalMb(totalKb / 1024);
            o.setMemUsedMb(usedKb / 1024);
            o.setMemUsedPct(totalKb > 0 ? round1(usedKb * 100.0 / totalKb) : 0);
        } catch (Exception ignored) {
            // 读不到留 0
        }

        try {
            java.lang.management.OperatingSystemMXBean os =
                    java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            o.setLoadAverage(round1(os.getSystemLoadAverage() < 0 ? 0 : os.getSystemLoadAverage()));
        } catch (Exception ignored) {
            // 同上
        }
    }

    /** 读 /proc/meminfo 成 Map（单位 KB） */
    private java.util.Map<String, Long> readMemInfo() throws java.io.IOException {
        java.util.Map<String, Long> map = new java.util.HashMap<>();
        for (String line : java.nio.file.Files.readAllLines(
                java.nio.file.Paths.get("/proc/meminfo"), java.nio.charset.StandardCharsets.UTF_8)) {
            int idx = line.indexOf(':');
            if (idx <= 0) {
                continue;
            }
            String key = line.substring(0, idx).trim();
            String[] parts = line.substring(idx + 1).trim().split("\\s+");
            if (parts.length > 0) {
                try {
                    map.put(key, Long.parseLong(parts[0]));
                } catch (NumberFormatException ignored) {
                    // 跳过
                }
            }
        }
        return map;
    }

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    /**
     * 库统计（只读 COUNT）：表数量 / 已应用迁移数 / 附件数。
     */
    public OpsDbStats dbStats() {
        OpsDbStats stats = new OpsDbStats();
        stats.setTableCount(count(
                "SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'"));
        stats.setFlywayCount(count("SELECT COUNT(*) FROM flyway_schema_history"));
        stats.setAttachmentCount(count("SELECT COUNT(*) FROM yc_sys_attachment"));
        return stats;
    }

    private long count(String sql) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class);
        return value == null ? 0L : value;
    }
}
