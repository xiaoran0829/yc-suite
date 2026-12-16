package com.huisong.system.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huisong.common.exception.BizException;
import com.huisong.framework.security.PermissionProvider;
import com.huisong.system.dto.RoleForm;
import com.huisong.system.entity.SysRole;
import com.huisong.system.entity.SysRoleMenu;
import com.huisong.system.entity.SysUserRole;
import com.huisong.system.mapper.SysRoleMapper;
import com.huisong.system.mapper.SysRoleMenuMapper;
import com.huisong.system.mapper.SysUserRoleMapper;
import com.huisong.system.service.impl.RoleServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 角色业务单元测试：超管角色是权限直通的口子，必须锁死。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
class RoleServiceImplTest {

    private SysRoleMapper roleMapper;
    private SysRoleMenuMapper roleMenuMapper;
    private SysUserRoleMapper userRoleMapper;
    private PermissionProvider permProvider;
    private RoleServiceImpl service;

    @BeforeEach
    void setUp() {
        roleMapper = Mockito.mock(SysRoleMapper.class);
        roleMenuMapper = Mockito.mock(SysRoleMenuMapper.class);
        userRoleMapper = Mockito.mock(SysUserRoleMapper.class);
        permProvider = Mockito.mock(PermissionProvider.class);
        service = new RoleServiceImpl(roleMapper, roleMenuMapper, userRoleMapper, permProvider);
        init(SysRole.class, "role-test");
        init(SysRoleMenu.class, "rolemenu-test");
        init(SysUserRole.class, "userrole-test");
    }

    private void init(Class<?> clazz, String name) {
        if (TableInfoHelper.getTableInfo(clazz) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), name), clazz);
        }
    }

    private SysRole role(Long id, String key) {
        SysRole r = new SysRole();
        r.setId(id);
        r.setRoleKey(key);
        r.setRoleName(key);
        return r;
    }

    private RoleForm form(String name, String key) {
        RoleForm f = new RoleForm();
        f.setRoleName(name);
        f.setRoleKey(key);
        return f;
    }

    @Test
    @DisplayName("权限字符必填")
    void createRequiresRoleKey() {
        BizException ex = assertThrows(BizException.class, () -> service.create(form("销售", null)));
        assertEquals(400, ex.getCode());
        verify(roleMapper, never()).insert(any(SysRole.class));
    }

    @Test
    @DisplayName("权限字符重复 → 400")
    void createRejectsDuplicateKey() {
        when(roleMapper.selectCount(any())).thenReturn(1L);
        BizException ex = assertThrows(BizException.class, () -> service.create(form("销售", "crm_sales")));
        assertEquals(400, ex.getCode());
    }

    @Test
    @DisplayName("权限字符曾被逻辑删除 → 还原复用（否则撞 uk_role_key 报 500）")
    void createRestoresLogicallyDeletedRoleKey() {
        when(roleMapper.selectCount(any())).thenReturn(0L);
        when(roleMapper.selectIdByRoleKeyIncludingDeleted("crm_sales_lead")).thenReturn(8L);
        // 第一次：判定“在用？”→ null（已被删）；第二次：还原后 assignMenus 里 requireRole 能查到
        when(roleMapper.selectById(8L)).thenReturn(null, role(8L, "crm_sales_lead"));
        RoleForm f = form("销售主管", "crm_sales_lead");
        f.setMenuIds(List.of(4100L));
        assertEquals(8L, service.create(f));
        verify(roleMapper).restoreById(8L);
        verify(roleMenuMapper).insert(any(SysRoleMenu.class));
    }

    @Test
    @DisplayName("超管角色不允许修改")
    void updateRejectsAdminRole() {
        when(roleMapper.selectById(1L)).thenReturn(role(1L, SysRole.ADMIN_KEY));
        BizException ex = assertThrows(BizException.class,
                () -> service.update(1L, form("超级管理员", SysRole.ADMIN_KEY)));
        assertEquals(409, ex.getCode());
        verify(roleMapper, never()).updateById(any(SysRole.class));
    }

    @Test
    @DisplayName("超管角色不允许删除")
    void deleteRejectsAdminRole() {
        when(roleMapper.selectById(1L)).thenReturn(role(1L, SysRole.ADMIN_KEY));
        BizException ex = assertThrows(BizException.class, () -> service.delete(1L));
        assertEquals(409, ex.getCode());
        verify(roleMapper, never()).deleteById(any(Long.class));
    }

    @Test
    @DisplayName("已分配给用户的角色不给删（先取消分配）")
    void deleteRejectsRoleInUse() {
        when(roleMapper.selectById(2L)).thenReturn(role(2L, "crm_sales_lead"));
        when(userRoleMapper.selectCount(any())).thenReturn(3L);
        BizException ex = assertThrows(BizException.class, () -> service.delete(2L));
        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("重设授权：全量覆盖（先清后插）")
    void assignMenusOverwrites() {
        when(roleMapper.selectById(2L)).thenReturn(role(2L, "crm_sales_lead"));
        service.assignMenus(2L, List.of(4100L, 4101L, 4200L));
        verify(roleMenuMapper).delete(any());
        ArgumentCaptor<SysRoleMenu> captor = ArgumentCaptor.forClass(SysRoleMenu.class);
        verify(roleMenuMapper, times(3)).insert(captor.capture());
        assertTrue(captor.getAllValues().stream().allMatch(rm -> rm.getRoleId().equals(2L)));
    }

    @Test
    @DisplayName("超管角色不参与菜单授权（走直通）")
    void assignMenusRejectsAdmin() {
        when(roleMapper.selectById(1L)).thenReturn(role(1L, SysRole.ADMIN_KEY));
        BizException ex = assertThrows(BizException.class, () -> service.assignMenus(1L, List.of(1100L)));
        assertEquals(409, ex.getCode());
        verify(roleMenuMapper, never()).insert(any(SysRoleMenu.class));
    }

    @Test
    @DisplayName("授权/删角色后清权限缓存（evict-on-write）")
    void evictsPermissionCacheOnWrite() {
        SysRole role = new SysRole();
        role.setId(7L);
        role.setRoleKey("crm_sales");
        role.setDataScope(SysRole.SCOPE_DEPT);
        when(roleMapper.selectById(7L)).thenReturn(role);

        // 重设授权 → 清缓存
        service.assignMenus(7L, List.of(101L, 102L));
        verify(permProvider, times(1)).evictCache();

        // 删角色 → 也清缓存
        when(roleMapper.selectById(8L)).thenReturn(role);
        when(userRoleMapper.selectCount(any())).thenReturn(0L);
        service.delete(8L);
        verify(permProvider, times(2)).evictCache();
    }
}
