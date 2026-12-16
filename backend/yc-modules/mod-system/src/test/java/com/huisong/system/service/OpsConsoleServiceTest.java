package com.huisong.system.service;

import com.huisong.system.dto.OpsDbStats;
import com.huisong.system.dto.OpsOverview;
import com.huisong.system.support.OpsLogTailReader;
import com.huisong.system.support.OpsMetrics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 运维台单元测试：纯逻辑换算 + 日志尾部降级 + overview/dbStats 组装（JdbcTemplate 用 mock）。
 *
 * @author 技术主管
 * @since 2026-10-07
 */
class OpsConsoleServiceTest {

    @Test
    @DisplayName("formatUptime：分段中文文案")
    void formatUptimeWorks() {
        assertEquals("0秒", OpsMetrics.formatUptime(-1));
        assertEquals("5秒", OpsMetrics.formatUptime(5_000));
        assertEquals("3分4秒", OpsMetrics.formatUptime(184_000));
        assertEquals("2时3分4秒", OpsMetrics.formatUptime(7_384_000));
        assertEquals("1天2时3分4秒", OpsMetrics.formatUptime(93_784_000));
    }

    @Test
    @DisplayName("toMb：字节转 MB，负数归 0")
    void toMbWorks() {
        assertEquals(0L, OpsMetrics.toMb(-1));
        assertEquals(1L, OpsMetrics.toMb(1024L * 1024L));
        assertEquals(3L, OpsMetrics.toMb(3L * 1024 * 1024 + 512));
    }

    @Test
    @DisplayName("日志尾部：取最后 N 行；缺失/空路径降级为提示串不抛异常")
    void tailReaderDegradesGracefully() throws Exception {
        Path tmp = Files.createTempFile("ops-log", ".log");
        try {
            Files.write(tmp, "l1\nl2\nl3\nl4\nl5\n".getBytes(StandardCharsets.UTF_8));
            assertEquals("l3\nl4\nl5", OpsLogTailReader.tail(tmp, 3));

            String missing = OpsLogTailReader.tail(tmp.resolveSibling("nope.log"), 10);
            assertTrue(missing.contains("日志不可读"), missing);
            assertTrue(OpsLogTailReader.tail(null, 10).contains("日志不可读"));
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    @Test
    @DisplayName("overview 组装：真实 JVM 指标 + 日志降级不抛异常")
    void overviewAssembles() {
        OpsConsoleService service = new OpsConsoleService(mock(JdbcTemplate.class));
        OpsOverview o = service.overview();
        assertNotNull(o);
        assertNotNull(o.getUptimeText());
        assertNotNull(o.getStartTime());
        assertTrue(o.getThreadCount() > 0);
        assertTrue(o.getAvailableProcessors() >= 1);
        assertNotNull(o.getLogTail());
        assertFalse(o.getLogTail().isEmpty());
    }

    @Test
    @DisplayName("dbStats：JdbcTemplate mock 组装三处计数")
    void dbStatsMapsCounts() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(42L);
        OpsDbStats stats = new OpsConsoleService(jdbc).dbStats();
        assertEquals(42L, stats.getTableCount());
        assertEquals(42L, stats.getFlywayCount());
        assertEquals(42L, stats.getAttachmentCount());
    }
}
