package com.huisong.framework.datascope;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * 数据权限切面单元测试：只管「片段拼得对不对」。
 *
 * 覆盖：超管 / 档位1 / 档位2 / 档位3 / 档位4 / 多角色并集 / 档位5 / 未登录 / 数据源缺位 / 部门缺失 / 列留空。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
class DataScopeAspectTest {

    private static final Long UID = 9001L;

    private ObjectProvider<DataScopeProvider> holder;
    private DataScopeProvider provider;
    private DataScopeAspect aspect;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        holder = Mockito.mock(ObjectProvider.class);
        provider = Mockito.mock(DataScopeProvider.class);
        when(holder.getIfAvailable()).thenReturn(provider);
        aspect = new DataScopeAspect(holder);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        DataScopeContext.clear();
    }

    private void loginAs(Long userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, AuthorityUtils.NO_AUTHORITIES));
    }

    private DataScope scope() {
        return scope("dept_id", "owner_id");
    }

    private DataScope scope(String deptColumn, String userColumn) {
        return new DataScope() {
            @Override
            public Class<? extends java.lang.annotation.Annotation> annotationType() {
                return DataScope.class;
            }

            @Override
            public String deptColumn() {
                return deptColumn;
            }

            @Override
            public String userColumn() {
                return userColumn;
            }
        };
    }

    @Test
    @DisplayName("超管：不限（片段为 null）")
    void adminUnlimited() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(true);
        assertNull(aspect.build(scope()));
    }

    @Test
    @DisplayName("档位1 全部：不限")
    void scopeAll() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.dataScopesOf(UID)).thenReturn(List.of(DataScopeAspect.SCOPE_ALL));
        assertNull(aspect.build(scope()));
    }

    @Test
    @DisplayName("档位1 混在其它档位里：仍不限（并集取最宽）")
    void scopeAllWins() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.dataScopesOf(UID)).thenReturn(List.of(2, 1, 4));
        assertNull(aspect.build(scope()));
    }

    @Test
    @DisplayName("档位2 本部门：dept_id = 本部门")
    void scopeDept() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.dataScopesOf(UID)).thenReturn(List.of(DataScopeAspect.SCOPE_DEPT));
        when(provider.deptIdOf(UID)).thenReturn(11L);
        assertEquals(" (dept_id = 11)", aspect.build(scope()));
    }

    @Test
    @DisplayName("档位3 本部门及以下：dept_id IN (自己+下级)")
    void scopeDeptTree() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.dataScopesOf(UID)).thenReturn(List.of(DataScopeAspect.SCOPE_DEPT_TREE));
        when(provider.deptIdOf(UID)).thenReturn(11L);
        when(provider.deptAndDescendantIdsOf(11L)).thenReturn(new java.util.LinkedHashSet<>(List.of(11L, 12L, 13L)));
        assertEquals(" (dept_id IN (11,12,13))", aspect.build(scope()));
    }

    @Test
    @DisplayName("档位4 仅本人：owner_id = 当前用户")
    void scopeSelf() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.dataScopesOf(UID)).thenReturn(List.of(DataScopeAspect.SCOPE_SELF));
        assertEquals(" (owner_id = 9001)", aspect.build(scope()));
    }

    @Test
    @DisplayName("档位5 自定义：dept_id IN (角色配置的部门)")
    void scopeCustom() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.dataScopesOf(UID)).thenReturn(List.of(DataScopeAspect.SCOPE_CUSTOM));
        when(provider.customDeptIdsOf(UID)).thenReturn(new java.util.LinkedHashSet<>(List.of(21L, 22L)));
        assertEquals(" (dept_id IN (21,22))", aspect.build(scope()));
    }

    @Test
    @DisplayName("多角色并集：2 与 4 用 OR 连起来")
    void multipleScopesUnion() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.dataScopesOf(UID)).thenReturn(List.of(DataScopeAspect.SCOPE_DEPT, DataScopeAspect.SCOPE_SELF));
        when(provider.deptIdOf(UID)).thenReturn(11L);
        String sql = aspect.build(scope());
        assertTrue(sql.contains("dept_id = 11"));
        assertTrue(sql.contains("owner_id = 9001"));
        assertTrue(sql.contains(" OR "));
    }

    @Test
    @DisplayName("未登录：拒绝可见（1 = 0）")
    void anonymousDenied() {
        assertEquals(" 1 = 0", aspect.build(scope()));
    }

    @Test
    @DisplayName("数据源未装配：拒绝可见")
    void missingProviderDenied() {
        loginAs(UID);
        when(holder.getIfAvailable()).thenReturn(null);
        assertEquals(" 1 = 0", aspect.build(scope()));
    }

    @Test
    @DisplayName("角色无任何档位：拒绝可见")
    void noScopeDenied() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.dataScopesOf(UID)).thenReturn(List.of());
        assertEquals(" 1 = 0", aspect.build(scope()));
    }

    @Test
    @DisplayName("档位2 但用户没设部门：拒绝可见")
    void scopeDeptWithoutDeptDenied() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.dataScopesOf(UID)).thenReturn(List.of(DataScopeAspect.SCOPE_DEPT));
        when(provider.deptIdOf(UID)).thenReturn(null);
        assertEquals(" 1 = 0", aspect.build(scope()));
    }

    @Test
    @DisplayName("表无部门列（deptColumn 留空）且只有部门档位：拒绝可见，不拼非法列名")
    void blankDeptColumnDenied() {
        loginAs(UID);
        when(provider.isAdmin(UID)).thenReturn(false);
        when(provider.dataScopesOf(UID)).thenReturn(List.of(DataScopeAspect.SCOPE_DEPT_TREE));
        when(provider.deptIdOf(UID)).thenReturn(11L);
        assertEquals(" 1 = 0", aspect.build(scope("", "owner_id")));
    }
}
