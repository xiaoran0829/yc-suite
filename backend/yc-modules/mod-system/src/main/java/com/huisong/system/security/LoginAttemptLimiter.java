package com.huisong.system.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 登录失败限流（账号 + IP 双维度：短窗计数 → 达阈锁定）。
 *
 * 口径（产品负责人约定 = 锁定策略，与 既有安全基线 对齐）：账号 5 次失败/15min → 锁 15min；IP 30 次/5min → 锁 5min。
 *
 * 设计原则：
 *  - **fail-open**：任何存储异常一律**放行**并记 warn，限流绝不把登录链路搞挂；
 *  - **时间窗自动解锁**（锁定键带 TTL，到点自动解）；
 *  - 账号维度**登录成功即清零**；IP 维度不清零（靠窗口滑出）；
 *  - 仅对**凭据失败**计数（停用账号等不计数）；
 *  - IP 维度支持**白名单**（内测 NAT/办公出口豁免，防自伤）；
 *  - 提供**人工解锁/观察**（供管理口调用）。
 *
 * 注：锁定判定与凭据错误**同码同体**（防账号枚举）由调用方（AuthServiceImpl）负责，本类只报"是否锁定"。
 *
 * @author 老周
 * @since 2026-10-06
 */
@Component
public class LoginAttemptLimiter {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptLimiter.class);

    private static final String KEY_FAIL_USER = "yc:login:fail:u:";
    private static final String KEY_FAIL_IP = "yc:login:fail:ip:";
    private static final String KEY_LOCK_USER = "yc:login:lock:u:";
    private static final String KEY_LOCK_IP = "yc:login:lock:ip:";

    private final LoginAttemptStore store;
    private final LoginLimitProperties props;
    private final ClientIpResolver ipResolver;

    public LoginAttemptLimiter(LoginAttemptStore store, LoginLimitProperties props, ClientIpResolver ipResolver) {
        this.store = store;
        this.props = props;
        this.ipResolver = ipResolver;
    }

    /** 账号或 IP 是否处于锁定期。 */
    public boolean isLocked(String username) {
        if (!props.isEnabled()) {
            return false;
        }
        if (locked(KEY_LOCK_USER + username)) {
            return true;
        }
        String ip = currentIp();
        return !isWhitelisted(ip) && locked(KEY_LOCK_IP + ip);
    }

    /** 记一次失败：账号 / IP 各自累加，达阈即加锁（白名单 IP 跳过 IP 维度）。 */
    public void onFailure(String username) {
        if (!props.isEnabled()) {
            return;
        }
        String ip = currentIp();
        long userFails = increment(KEY_FAIL_USER + username, props.getFailWindow());
        if (userFails >= props.getFailMax()) {
            flag(KEY_LOCK_USER + username, props.getLockDuration());
        }
        if (!isWhitelisted(ip)) {
            long ipFails = increment(KEY_FAIL_IP + ip, props.getIpFailWindow());
            if (ipFails >= props.getIpFailMax()) {
                flag(KEY_LOCK_IP + ip, props.getIpLockDuration());
            }
        }
    }

    /** 登录成功：账号维度计数清零。 */
    public void onSuccess(String username) {
        if (!props.isEnabled()) {
            return;
        }
        try {
            store.delete(KEY_FAIL_USER + username);
        } catch (Exception e) {
            log.warn("登录限流清零失败（忽略） key={} err={}", KEY_FAIL_USER + username, e.getMessage());
        }
    }

    /** 人工解锁账号（清锁定 + 失败计数）。 */
    public void unlockUser(String username) {
        delete(KEY_LOCK_USER + username);
        delete(KEY_FAIL_USER + username);
    }

    /** 人工解锁 IP（清锁定 + 失败计数）。 */
    public void unlockIp(String ip) {
        delete(KEY_LOCK_IP + ip);
        delete(KEY_FAIL_IP + ip);
    }

    /** 观察：当前所有锁定项 key → 剩余秒。 */
    public Map<String, Long> listLocks() {
        try {
            return store.locks();
        } catch (Exception e) {
            log.warn("登录限流观察失败 err={}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /** 锁定剩余秒数（账号 / IP 取较大者）；未锁 → 0。供 429 的 Retry-After 使用。 */
    public long lockRemainingSeconds(String username) {
        if (!props.isEnabled()) {
            return 0L;
        }
        long user = ttl(KEY_LOCK_USER + username);
        String ip = currentIp();
        long ipTtl = isWhitelisted(ip) ? 0L : ttl(KEY_LOCK_IP + ip);
        return Math.max(user, ipTtl);
    }

    private long ttl(String key) {
        try {
            Long t = store.ttlSeconds(key);
            return (t == null || t < 0) ? 0L : t;
        } catch (Exception e) {
            return 0L;
        }
    }

    private String currentIp() {
        try {
            String ip = ipResolver.resolve();
            return (ip == null || ip.isBlank()) ? "unknown" : ip;
        } catch (Exception e) {
            return "unknown";
        }
    }

    private boolean isWhitelisted(String ip) {
        List<String> whitelist = props.getIpWhitelist();
        if (whitelist == null || whitelist.isEmpty() || ip == null) {
            return false;
        }
        for (String pattern : whitelist) {
            if (matches(ip, pattern)) {
                return true;
            }
        }
        return false;
    }

    /** 支持精确 IP 与 IPv4 CIDR（如 10.0.0.0/8）。 */
    private boolean matches(String ip, String pattern) {
        String p = pattern.trim();
        if (p.isEmpty()) {
            return false;
        }
        if (!p.contains("/")) {
            return p.equals(ip);
        }
        String[] parts = p.split("/");
        Long target = ipv4ToLong(ip);
        Long net = ipv4ToLong(parts[0]);
        if (target == null || net == null) {
            return false;
        }
        try {
            int bits = Integer.parseInt(parts[1].trim());
            if (bits < 0 || bits > 32) {
                return false;
            }
            long mask = bits == 0 ? 0L : (0xFFFFFFFFL << (32 - bits)) & 0xFFFFFFFFL;
            return (target & mask) == (net & mask);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private Long ipv4ToLong(String ip) {
        if (ip == null || ip.isBlank() || ip.indexOf(':') >= 0) {
            return null;
        }
        String[] seg = ip.trim().split("\\.");
        if (seg.length != 4) {
            return null;
        }
        long value = 0L;
        for (String s : seg) {
            try {
                int v = Integer.parseInt(s);
                if (v < 0 || v > 255) {
                    return null;
                }
                value = (value << 8) | v;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return value;
    }

    private boolean locked(String key) {
        try {
            return store.hasFlag(key);
        } catch (Exception e) {
            log.warn("登录限流查询失败，放行（fail-open） key={} err={}", key, e.getMessage());
            return false;
        }
    }

    private long increment(String key, Duration ttl) {
        try {
            return store.increment(key, ttl);
        } catch (Exception e) {
            log.warn("登录限流计数失败，放行（fail-open） key={} err={}", key, e.getMessage());
            return 0L;
        }
    }

    private void flag(String key, Duration ttl) {
        try {
            store.setFlag(key, ttl);
        } catch (Exception e) {
            log.warn("登录限流加锁失败（忽略） key={} err={}", key, e.getMessage());
        }
    }

    private void delete(String key) {
        try {
            store.delete(key);
        } catch (Exception e) {
            log.warn("登录限流解锁失败（忽略） key={} err={}", key, e.getMessage());
        }
    }
}
