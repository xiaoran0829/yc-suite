package com.huisong.common.security;

/**
 * 当前请求的租户上下文。
 *
 * <p>由 JwtAuthenticationFilter 在认证通过后按令牌 tid 写入，请求结束必须清理；
 * 未设置时默认 0（默认租户），兼容存量单租户数据。</p>
 */
public final class TenantContext {

    public static final long DEFAULT_TENANT_ID = 0L;

    private static final ThreadLocal<Long> HOLDER = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> PLATFORM_ADMIN = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(Long tenantId) {
        HOLDER.set(tenantId == null ? DEFAULT_TENANT_ID : tenantId);
    }

    public static long getTenantId() {
        Long v = HOLDER.get();
        return v == null ? DEFAULT_TENANT_ID : v;
    }

    /** 当前登录是否平台超级管理员（role_key=admin；可跨租户视角且不受租户数据权限限制） */
    public static void setPlatformAdmin(boolean flag) {
        PLATFORM_ADMIN.set(flag);
    }

    public static boolean isPlatformAdmin() {
        return Boolean.TRUE.equals(PLATFORM_ADMIN.get());
    }

    public static void clear() {
        HOLDER.remove();
        PLATFORM_ADMIN.remove();
    }
}
