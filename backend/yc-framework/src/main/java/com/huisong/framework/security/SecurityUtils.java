package com.huisong.framework.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 登录用户上下文读取工具。
 *
 * JwtAuthenticationFilter 认证通过后把 userId 放进 SecurityContext 的 principal，
 * 这里统一取，避免各处重复写「principal 是不是 Long」的判断。
 *
 * @author 老周
 * @since 2026-10-05
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /**
     * 当前登录用户 ID。
     *
     * @return 未登录/匿名时返回 {@code null}（区别于「系统写入」用的 0）
     */
    public static Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Long)) {
            return null;
        }
        return (Long) auth.getPrincipal();
    }
}
