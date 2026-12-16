package com.huisong.system.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huisong.common.exception.BizException;
import com.huisong.framework.security.PermissionProvider;
import com.huisong.system.entity.SysMenu;
import com.huisong.system.entity.SysRoleMenu;
import com.huisong.system.mapper.SysMenuMapper;
import com.huisong.system.mapper.SysRoleMenuMapper;
import com.huisong.system.service.impl.MenuServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 菜单业务单元测试。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
class MenuServiceImplTest {

    private SysMenuMapper menuMapper;
    private SysRoleMenuMapper roleMenuMapper;
    private PermissionProvider permProvider;
    private MenuServiceImpl service;

    @BeforeEach
    void setUp() {
        menuMapper = Mockito.mock(SysMenuMapper.class);
        roleMenuMapper = Mockito.mock(SysRoleMenuMapper.class);
        permProvider = Mockito.mock(PermissionProvider.class);
        service = new MenuServiceImpl(menuMapper, roleMenuMapper, permProvider);
        if (TableInfoHelper.getTableInfo(SysMenu.class) == null) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), "menu-test"), SysMenu.class);
        }
        if (TableInfoHelper.getTableInfo(SysRoleMenu.class) == null) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), "rolemenu-test"), SysRoleMenu.class);
        }
    }

    private SysMenu menu(Long id, String type, String perms) {
        SysMenu m = new SysMenu();
        m.setId(id);
        m.setParentId(0L);
        m.setMenuName("测试菜单");
        m.setMenuType(type);
        m.setPerms(perms);
        return m;
    }

    @Test
    @DisplayName("菜单类型非法直接拦掉")
    void createRejectsIllegalType() {
        BizException ex = assertThrows(BizException.class,
                () -> service.create(menu(null, "X", null)));
        assertEquals(400, ex.getCode());
        verify(menuMapper, never()).insert(any(SysMenu.class));
    }

    @Test
    @DisplayName("权限标识重复 → 400（改了要同步代码里的 @PreAuthorize）")
    void createRejectsDuplicatePerms() {
        when(menuMapper.selectCount(any())).thenReturn(1L);
        BizException ex = assertThrows(BizException.class,
                () -> service.create(menu(null, "C", "sys:user:list")));
        assertEquals(400, ex.getCode());
    }

    @Test
    @DisplayName("有子节点的菜单不给删")
    void deleteRejectedWhenHasChildren() {
        when(menuMapper.selectById(1L)).thenReturn(menu(1L, "M", null));
        when(menuMapper.selectCount(any())).thenReturn(3L);
        BizException ex = assertThrows(BizException.class, () -> service.delete(1L));
        assertEquals(409, ex.getCode());
        verify(menuMapper, never()).deleteById(any(Long.class));
    }

    @Test
    @DisplayName("删菜单先把角色授权断干净，避免脏授权")
    void deleteRemovesRoleBindingsFirst() {
        when(menuMapper.selectById(1L)).thenReturn(menu(1L, "F", "oa:notice:add"));
        when(menuMapper.selectCount(any())).thenReturn(0L);
        service.delete(1L);
        verify(roleMenuMapper).delete(any());
        verify(menuMapper).deleteById(1L);
    }

    @Test
    @DisplayName("改菜单 perms 后清权限缓存（evict-on-write）")
    void evictsPermissionCacheOnWrite() {
        when(menuMapper.selectById(5L)).thenReturn(new SysMenu());
        when(menuMapper.selectCount(any())).thenReturn(0L);
        service.delete(5L);
        verify(permProvider).evictCache();
    }
}
