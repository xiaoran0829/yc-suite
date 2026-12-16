package com.huisong.system.security;

import com.huisong.system.entity.SysDept;
import com.huisong.system.entity.SysUser;
import com.huisong.system.mapper.SysDeptMapper;
import com.huisong.system.mapper.SysPermissionMapper;
import com.huisong.system.mapper.SysRoleDeptMapper;
import com.huisong.system.mapper.SysRoleMapper;
import com.huisong.system.mapper.SysUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * 数据权限数据源（平台域）单元测试：部门下钻、档位聚合、自定义部门、超管判定。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
class SysDataScopeProviderTest {

    private SysPermissionMapper permissionMapper;
    private SysRoleMapper roleMapper;
    private SysRoleDeptMapper roleDeptMapper;
    private SysUserMapper userMapper;
    private SysDeptMapper deptMapper;

    private SysDataScopeProvider provider;

    @BeforeEach
    void setUp() {
        permissionMapper = Mockito.mock(SysPermissionMapper.class);
        roleMapper = Mockito.mock(SysRoleMapper.class);
        roleDeptMapper = Mockito.mock(SysRoleDeptMapper.class);
        userMapper = Mockito.mock(SysUserMapper.class);
        deptMapper = Mockito.mock(SysDeptMapper.class);
        provider = new SysDataScopeProvider(permissionMapper, roleMapper, roleDeptMapper, userMapper, deptMapper);
    }

    private SysDept dept(long id, long parentId) {
        SysDept d = new SysDept();
        d.setId(id);
        d.setParentId(parentId);
        d.setDeptName("D" + id);
        return d;
    }

    @Test
    @DisplayName("部门下钻：自己 + 全部下级（多层）")
    void deptAndDescendants() {
        when(deptMapper.selectList(any())).thenReturn(List.of(
                dept(1, 0), dept(11, 1), dept(12, 11), dept(13, 12), dept(21, 1)));
        assertEquals(Set.of(11L, 12L, 13L), provider.deptAndDescendantIdsOf(11L));
        assertEquals(Set.of(1L, 11L, 12L, 13L, 21L), provider.deptAndDescendantIdsOf(1L));
    }

    @Test
    @DisplayName("部门数据成环：不卡死，按可达集合返回")
    void deptCycleSafe() {
        when(deptMapper.selectList(any())).thenReturn(List.of(dept(11, 12), dept(12, 11)));
        Set<Long> ids = provider.deptAndDescendantIdsOf(11L);
        assertEquals(Set.of(11L, 12L), ids);
    }

    @Test
    @DisplayName("部门不存在：空集合（切面据此拒可见）")
    void deptMissing() {
        when(deptMapper.selectList(any())).thenReturn(List.of(dept(1, 0)));
        assertTrue(provider.deptAndDescendantIdsOf(99L).isEmpty());
        assertTrue(provider.deptAndDescendantIdsOf(null).isEmpty());
    }

    @Test
    @DisplayName("档位聚合：直接取角色 data_scope 列表；无用户返回空")
    void dataScopes() {
        when(roleMapper.selectDataScopesByUserId(9001L)).thenReturn(List.of(3, 2));
        assertEquals(List.of(3, 2), provider.dataScopesOf(9001L));
        assertTrue(provider.dataScopesOf(null).isEmpty());
    }

    @Test
    @DisplayName("自定义部门：去重去空；无用户返回空")
    void customDepts() {
        when(roleDeptMapper.selectDeptIdsByUserId(9001L)).thenReturn(java.util.Arrays.asList(21L, 21L, null, 22L));
        assertEquals(Set.of(21L, 22L), provider.customDeptIdsOf(9001L));
        assertTrue(provider.customDeptIdsOf(null).isEmpty());
    }

    @Test
    @DisplayName("超管判定：查得到 admin 角色即超管")
    void admin() {
        when(permissionMapper.countAdminRole(1L)).thenReturn(1);
        when(permissionMapper.countAdminRole(9001L)).thenReturn(0);
        assertTrue(provider.isAdmin(1L));
        assertFalse(provider.isAdmin(9001L));
        assertFalse(provider.isAdmin(null));
    }

    @Test
    @DisplayName("用户部门：取用户表 dept_id；用户不存在返回 null")
    void deptOfUser() {
        SysUser u = new SysUser();
        u.setId(9001L);
        u.setDeptId(11L);
        when(userMapper.selectById(9001L)).thenReturn(u);
        when(userMapper.selectById(anyLong())).thenReturn(u);
        assertEquals(11L, provider.deptIdOf(9001L));
        when(userMapper.selectById(anyLong())).thenReturn(null);
        assertNull(provider.deptIdOf(8000L));
        assertNull(provider.deptIdOf(null));
    }
}
