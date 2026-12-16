package com.huisong.system.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 登录限流单测（锁定策略口径）：达阈 / 自动解锁 / 成功清零 / IP 维度 / 白名单 / 人工解锁 / fail-open / 不误伤 / 开关。
 *
 * @author 老周
 * @since 2026-10-06
 */
class LoginAttemptLimiterTest {

    /** 可控时钟（毫秒）。 */
    private final AtomicLong clock = new AtomicLong(0L);
    private final InMemoryLoginAttemptStore store = new InMemoryLoginAttemptStore(clock::get);
    private final ClientIpResolver resolver = mock(ClientIpResolver.class);

    private LoginLimitProperties props() {
        return props("");
    }

    /** 阈值与口径一致：账号 5/15min→锁 15min；IP 30/5min→锁 5min。 */
    private LoginLimitProperties props(String whitelist) {
        return new LoginLimitProperties(true, 5, "15m", "15m", 30, "5m", "5m", whitelist);
    }

    private LoginAttemptLimiter limiter() {
        when(resolver.resolve()).thenReturn("10.0.0.1");
        return new LoginAttemptLimiter(store, props(), resolver);
    }

    @Test
    void 达阈即锁_账号维度() {
        LoginAttemptLimiter limiter = limiter();
        for (int i = 0; i < 4; i++) {
            limiter.onFailure("admin");
        }
        assertFalse(limiter.isLocked("admin"));   // 4 < 5
        limiter.onFailure("admin");               // 第 5 次
        assertTrue(limiter.isLocked("admin"));
    }

    @Test
    void 自动解锁_时间窗到期即解() {
        LoginAttemptLimiter limiter = limiter();
        for (int i = 0; i < 5; i++) {
            limiter.onFailure("admin");
        }
        assertTrue(limiter.isLocked("admin"));
        // 推进 15min + 1ms，锁定自动到期（非永久）
        clock.addAndGet(Duration.ofMinutes(15).toMillis() + 1);
        assertFalse(limiter.isLocked("admin"));
    }

    @Test
    void 成功清零_账号维度() {
        LoginAttemptLimiter limiter = limiter();
        for (int i = 0; i < 4; i++) {
            limiter.onFailure("admin");
        }
        limiter.onSuccess("admin");
        for (int i = 0; i < 4; i++) {
            limiter.onFailure("admin");
        }
        assertFalse(limiter.isLocked("admin"));   // 清除零则累计 8 次已锁
    }

    @Test
    void IP维度_多账号同IP也锁() {
        LoginAttemptLimiter limiter = limiter();
        for (int i = 0; i < 30; i++) {
            limiter.onFailure("user" + i);   // 账号维度各 1 次（不达阈），IP 维度累计 30
        }
        assertTrue(limiter.isLocked("brand-new-user"));
    }

    @Test
    void 白名单_豁免IP维度防自伤() {
        when(resolver.resolve()).thenReturn("10.0.0.1");
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(store, props("10.0.0.1"), resolver);
        for (int i = 0; i < 30; i++) {
            limiter.onFailure("user" + i);
        }
        assertFalse(limiter.isLocked("brand-new-user"));   // IP 维度被白名单豁免
    }

    @Test
    void 人工解锁() {
        LoginAttemptLimiter limiter = limiter();
        for (int i = 0; i < 5; i++) {
            limiter.onFailure("admin");
        }
        assertTrue(limiter.isLocked("admin"));
        limiter.unlockUser("admin");
        assertFalse(limiter.isLocked("admin"));
    }

    @Test
    void 观察_列出当前锁定项() {
        LoginAttemptLimiter limiter = limiter();
        for (int i = 0; i < 5; i++) {
            limiter.onFailure("admin");
        }
        assertTrue(limiter.listLocks().keySet().stream().anyMatch(k -> k.endsWith(":admin")));
    }

    @Test
    void 未知账号也会被锁_防枚举() {
        LoginAttemptLimiter limiter = limiter();
        for (int i = 0; i < 5; i++) {
            limiter.onFailure("ghost");   // 不存在的账号
        }
        assertTrue(limiter.isLocked("ghost"));   // 与真账号表现一致（无枚举 oracle）
        assertTrue(limiter.lockRemainingSeconds("ghost") > 0);
    }

    @Test
    void failOpen_存储异常时放行且不抛() {
        LoginAttemptStore bad = mock(LoginAttemptStore.class);
        when(bad.hasFlag(anyString())).thenThrow(new RuntimeException("redis down"));
        when(bad.increment(anyString(), any())).thenThrow(new RuntimeException("redis down"));
        when(resolver.resolve()).thenReturn("10.0.0.1");
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(bad, props(), resolver);

        assertFalse(limiter.isLocked("admin"));
        assertDoesNotThrow(() -> limiter.onFailure("admin"));
        assertDoesNotThrow(() -> limiter.onSuccess("admin"));
    }

    @Test
    void 不误伤_阈值以下正常放行() {
        LoginAttemptLimiter limiter = limiter();
        for (int i = 0; i < 4; i++) {
            limiter.onFailure("admin");
        }
        assertFalse(limiter.isLocked("admin"));
    }

    @Test
    void 开关关闭_完全放行() {
        LoginLimitProperties off = new LoginLimitProperties(false, 5, "15m", "15m", 30, "5m", "5m", "");
        when(resolver.resolve()).thenReturn("10.0.0.1");
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(store, off, resolver);
        for (int i = 0; i < 50; i++) {
            limiter.onFailure("admin");
        }
        assertFalse(limiter.isLocked("admin"));
    }

    @Test
    void CIDR白名单匹配() {
        when(resolver.resolve()).thenReturn("10.5.6.7");
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(store, props("10.0.0.0/8"), resolver);
        for (int i = 0; i < 30; i++) {
            limiter.onFailure("user" + i);
        }
        assertFalse(limiter.isLocked("brand-new-user"));
    }
}
