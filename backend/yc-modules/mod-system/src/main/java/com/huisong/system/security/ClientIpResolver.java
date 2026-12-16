package com.huisong.system.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 解析真实客户端 IP（用于登录限流的 IP 维度）。
 *
 * 【信任边界 — 关键，据运维 tcpdump 实证 2026-10-06】
 * 请求头逐跳（客户端 → ECS nginx → frp → 202 nginx → app:8080）：
 *  - ECS `/api/`：`X-Real-IP $remote_addr`（**真实客户端，覆写**）、`X-Forwarded-For $proxy_add_x_forwarded_for`（**追加**真实客户端）；
 *  - 202 `/api/`：`X-Real-IP $remote_addr`（**被改写成隧道源 127.0.0.1 ❌**）、`XFF` 再追加 `127.0.0.1`。
 *  实测到 app 的头：`XFF: 203.0.113.10, 127.0.0.1`；`X-Real-IP: 127.0.0.1`。
 *
 * 因此取值规则：
 *  1) `X-Real-IP` **仅当为公网/非内网时**才采信（生产当前为 127.0.0.1 → 自动跳过）；
 *  2) 否则读 `X-Forwarded-For`，**从右往左跳过内网/回环跳**，取最右**非内网**跳
 *     （= ECS 追加的真实客户端；左侧前缀为客户端自带、**可伪造，绝不取**）；
 *  3) 末选 `remoteAddr`。
 *
 * 注：202 侧 `remoteAddr` 经 frp 隧道会变成隧道源，单靠它不可用。
 *
 * @author 老周
 * @since 2026-10-06
 */
@Component
public class ClientIpResolver {

    public String resolve() {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return "unknown";
        }
        HttpServletRequest req = attrs.getRequest();

        // 1) X-Real-IP：仅当非内网才采信（202 会把它改写成隧道源，不能盲信）
        String realIp = req.getHeader("X-Real-IP");
        if (usable(realIp) && !isInternalIp(realIp.trim())) {
            return realIp.trim();
        }

        // 2) X-Forwarded-For：从右往左取首个“非内网”跳（左侧可伪造，不取）
        String xff = req.getHeader("X-Forwarded-For");
        if (usable(xff)) {
            String[] parts = xff.split(",");
            for (int i = parts.length - 1; i >= 0; i--) {
                String p = parts[i].trim();
                if (usable(p) && !isInternalIp(p)) {
                    return p;
                }
            }
            // 全为内网：退而取最右非空值
            for (int i = parts.length - 1; i >= 0; i--) {
                String p = parts[i].trim();
                if (usable(p)) {
                    return p;
                }
            }
        }

        // 3) 直连
        return req.getRemoteAddr();
    }

    private boolean usable(String value) {
        return value != null && !value.isBlank() && !"unknown".equalsIgnoreCase(value.trim());
    }

    /** 是否为内网/回环/链路本地/未指定地址（这些跳不可作为“真实客户端”）。 */
    private boolean isInternalIp(String ip) {
        if (ip == null || ip.isBlank()) {
            return true;
        }
        String v = ip.trim().toLowerCase();
        if (v.equals("unknown") || v.equals("0.0.0.0") || v.equals("::1") || v.equals("0:0:0:0:0:0:0:1")) {
            return true;
        }
        if (v.startsWith("127.") || v.startsWith("10.") || v.startsWith("192.168.") || v.startsWith("169.254.")) {
            return true;
        }
        if (v.startsWith("172.")) {
            String[] seg = v.split("\\.");
            if (seg.length >= 2) {
                try {
                    int second = Integer.parseInt(seg[1]);
                    return second >= 16 && second <= 31;
                } catch (NumberFormatException ignored) {
                    return true;
                }
            }
            return true;
        }
        // IPv6 链路本地 fe80::/10 与唯一本地 fc00::/7
        return v.startsWith("fe80") || v.startsWith("fc") || v.startsWith("fd");
    }
}
