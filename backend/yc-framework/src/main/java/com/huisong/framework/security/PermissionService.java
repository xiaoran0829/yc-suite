package com.huisong.framework.security;

import com.huisong.common.security.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * 权限校验服务（供 @PreAuthorize("@ss.hasPermi('...')") 调用）。
 *
 * M2 之前是「已登录即放行」的打底实现，M3 换成真校验：按登录用户的角色 → 菜单 perms 判断，
 * 超管（role_key = admin）直通。权限数据取不到、或未登录时一律**拒绝**（保守策略，宁可 403 不可漏放）。
 *
 * @author 老周
 * @since 2026-10-05
 */
@Service("ss")
public class PermissionService {

    private static final Logger log = LoggerFactory.getLogger(PermissionService.class);

    private final ObjectProvider<PermissionProvider> providerHolder;

    public PermissionService(ObjectProvider<PermissionProvider> providerHolder) {
        this.providerHolder = providerHolder;
    }

    /**
     * 是否拥有某权限标识。
     *
     * @param permission 权限串，如 ct:contract:list；空串视为「无需权限」放行（用于无鉴权注解的兜底调用）
     */
    public boolean hasPermi(String permission) {
        if (permission == null || permission.isBlank()) {
            return true;
        }
        if (TenantContext.isPlatformAdmin()) {
            return true;
        }
        Long userId = SecurityUtils.currentUserId();
        if (userId == null) {
            // 未登录不放行；正常流程里 Security 链会先拦 401，能走到这通常是内部调用漏了认证
            log.warn("权限校验：请求无登录用户 perm={}", permission);
            return false;
        }
        PermissionProvider provider = providerHolder.getIfAvailable();
        if (provider == null) {
            log.warn("权限校验：权限数据源未装配（mod-system 未引入？）uid={} perm={}", userId, permission);
            return false;
        }
        if (provider.isAdmin(userId)) {
            return true;
        }
        boolean allowed = provider.permissionsOf(userId).contains(permission);
        if (!allowed) {
            log.warn("权限不足 uid={} perm={}", userId, permission);
        }
        return allowed;
    }
}
