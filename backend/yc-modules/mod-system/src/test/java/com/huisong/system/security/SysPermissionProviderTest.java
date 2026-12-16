package com.huisong.system.security;

import com.huisong.system.mapper.SysPermissionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 权限数据源单元测试（含缓存行为）。
 *
 * @author 老周
 * @since 2026-10-05
 */
class SysPermissionProviderTest {

    private static final Long UID = 2001L;

    private SysPermissionMapper mapper;
    private SysPermissionProvider provider;

    @BeforeEach
    void setUp() {
        mapper = Mockito.mock(SysPermissionMapper.class);
        provider = new SysPermissionProvider(mapper);
    }

    @Test
    @DisplayName("超管角色：isAdmin 为真，且不再多查权限串")
    void adminUser() {
        when(mapper.countAdminRole(UID)).thenReturn(1);
        assertTrue(provider.isAdmin(UID));
        assertTrue(provider.permissionsOf(UID).isEmpty());
        // 第二次调用走缓存，不再打库
        provider.isAdmin(UID);
        verify(mapper, times(1)).countAdminRole(UID);
    }

    @Test
    @DisplayName("普通用户：perms 来自角色绑定的菜单")
    void normalUserPerms() {
        when(mapper.countAdminRole(UID)).thenReturn(0);
        when(mapper.selectPermsByUserId(UID)).thenReturn(List.of("oa:notice:list", "oa:notice:query"));
        assertEquals(Set.of("oa:notice:list", "oa:notice:query"), provider.permissionsOf(UID));
        assertFalse(provider.isAdmin(UID));
    }

    @Test
    @DisplayName("同用户重复查询：命中缓存，只查一次库")
    void cacheHits() {
        when(mapper.countAdminRole(UID)).thenReturn(0);
        when(mapper.selectPermsByUserId(UID)).thenReturn(List.of("wf:task:todo"));
        provider.permissionsOf(UID);
        provider.permissionsOf(UID);
        provider.permissionsOf(UID);
        verify(mapper, times(1)).selectPermsByUserId(UID);
    }

    @Test
    @DisplayName("空用户：不查库，直接空集/非超管")
    void nullUser() {
        assertFalse(provider.isAdmin(null));
        assertTrue(provider.permissionsOf(null).isEmpty());
        verify(mapper, times(0)).countAdminRole(Mockito.any());
    }

    @Test
    @DisplayName("evict-on-write：写路径清缓存后，下次查询重新打库（改完即生效）")
    void evictOnWrite() {
        when(mapper.countAdminRole(UID)).thenReturn(0);
        when(mapper.selectPermsByUserId(UID)).thenReturn(List.of("crm:customer:list"));
        assertEquals(Set.of("crm:customer:list"), provider.permissionsOf(UID));
        verify(mapper, times(1)).selectPermsByUserId(UID);

        // 管理端改了授权 → 写路径清缓存
        provider.evictCache();

        // 再查：不吃旧缓存，重新打库拿到新授权
        when(mapper.selectPermsByUserId(UID)).thenReturn(List.of("crm:customer:list", "sys:dept:list"));
        assertEquals(Set.of("crm:customer:list", "sys:dept:list"), provider.permissionsOf(UID));
        verify(mapper, times(2)).selectPermsByUserId(UID);
    }
}
