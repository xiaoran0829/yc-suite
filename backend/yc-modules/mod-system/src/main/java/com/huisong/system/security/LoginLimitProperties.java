package com.huisong.system.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

/**
 * 登录限流配置项（阈值全部可经环境变量覆盖）。
 *
 * 口径（与 既有安全基线 对齐，产品负责人约定 = 锁定策略）：账号 5 次失败/15min → 锁 15min；IP 30 次/5min → 锁 5min。
 *
 * @author 老周
 * @since 2026-10-06
 */
@Component
public class LoginLimitProperties {

    private final boolean enabled;
    private final int failMax;
    private final Duration failWindow;
    private final Duration lockDuration;
    private final int ipFailMax;
    private final Duration ipFailWindow;
    private final Duration ipLockDuration;
    private final List<String> ipWhitelist;

    public LoginLimitProperties(
            @Value("${yc.security.login-limit.enabled:true}") boolean enabled,
            @Value("${yc.security.login-limit.fail-max:5}") int failMax,
            @Value("${yc.security.login-limit.fail-window:15m}") String failWindow,
            @Value("${yc.security.login-limit.lock-duration:15m}") String lockDuration,
            @Value("${yc.security.login-limit.ip-fail-max:30}") int ipFailMax,
            @Value("${yc.security.login-limit.ip-fail-window:5m}") String ipFailWindow,
            @Value("${yc.security.login-limit.ip-lock-duration:5m}") String ipLockDuration,
            @Value("${yc.security.login-limit.ip-whitelist:}") String ipWhitelist) {
        this.enabled = enabled;
        this.failMax = failMax;
        this.failWindow = DurationStyle.detectAndParse(failWindow);
        this.lockDuration = DurationStyle.detectAndParse(lockDuration);
        this.ipFailMax = ipFailMax;
        this.ipFailWindow = DurationStyle.detectAndParse(ipFailWindow);
        this.ipLockDuration = DurationStyle.detectAndParse(ipLockDuration);
        this.ipWhitelist = parseWhitelist(ipWhitelist);
    }

    private static List<String> parseWhitelist(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int getFailMax() {
        return failMax;
    }

    public Duration getFailWindow() {
        return failWindow;
    }

    public Duration getLockDuration() {
        return lockDuration;
    }

    public int getIpFailMax() {
        return ipFailMax;
    }

    public Duration getIpFailWindow() {
        return ipFailWindow;
    }

    public Duration getIpLockDuration() {
        return ipLockDuration;
    }

    public List<String> getIpWhitelist() {
        return ipWhitelist;
    }
}
