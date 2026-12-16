package com.huisong.framework.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * 权限校验单元测试。
 *
 * 覆盖 5 类分支：超管直通 / 有权限 / 无权限 / 未登录 / 数据源缺位。
 *
 * @author 老周
 * @since 2026-10-05
 */
class PermissionServiceTest {

    private static final Long UID = 1001L;

    private ObjectProvider<PermissionProvider> holder;
    private PermissionProvider provider;
    private PermissionService permissionService;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        holder = Mockito.mock(ObjectProvider.class);
        provider = Mockito.mock(PermissionProvider.class);
        when(holder.getIfAvailable()).thenReturn(provider);
        permissionService = new PermissionService(holder);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(Long userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, AuthorityUtils.NO_AUTHORITIES));
    }

    @Test
    @DisplayName("超管：不受权限串限制，直接放行")
    void adminPassesEverything() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(true);
        assertTrue(permissionService.hasPermi("ct:contract:archive"));
    }

    @Test
    @DisplayName("普通用户：持有该权限放行")
    void normalUserWithPermi() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.permissionsOf(UID)).thenReturn(Set.of("crm:customer:list"));
        assertTrue(permissionService.hasPermi("crm:customer:list"));
    }

    @Test
    @DisplayName("普通用户：无该权限拒绝")
    void normalUserWithoutPermi() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.permissionsOf(UID)).thenReturn(Set.of("crm:customer:list"));
        assertFalse(permissionService.hasPermi("ct:contract:archive"));
    }

    @Test
    @DisplayName("未登录：一律拒绝（不能因为拿不到人就放行）")
    void anonymousDenied() {
        assertFalse(permissionService.hasPermi("crm:customer:list"));
    }

    @Test
    @DisplayName("权限数据源未装配：拒绝（保守策略）")
    void missingProviderDenied() {
        loginAs(UID);
        when(holder.getIfAvailable()).thenReturn(null);
        assertFalse(permissionService.hasPermi("crm:customer:list"));
    }

    @Test
    @DisplayName("空权限串：视为无需权限，放行")
    void blankPermiPasses() {
        loginAs(UID);
        assertTrue(permissionService.hasPermi("  "));
    }
}
