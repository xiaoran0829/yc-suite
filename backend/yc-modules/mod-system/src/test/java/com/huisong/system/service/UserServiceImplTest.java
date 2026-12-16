package com.huisong.system.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huisong.common.exception.BizException;
import com.huisong.framework.security.PermissionProvider;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.system.dto.UserForm;
import com.huisong.system.entity.SysUser;
import com.huisong.system.entity.SysUserRole;
import com.huisong.system.mapper.SysUserMapper;
import com.huisong.system.mapper.SysUserRoleMapper;
import com.huisong.system.service.impl.UserServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户业务单元测试：账号/密码入口 + 内置超管保护线。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
class UserServiceImplTest {

    private static final String ENCODED = "$2a$10$encodedencodedencodedencodedencodedencodedencodedencod";

    private SysUserMapper userMapper;
    private SysUserRoleMapper userRoleMapper;
    private PasswordEncoder encoder;
    private PermissionProvider permProvider;
    private UserServiceImpl service;

    @BeforeEach
    void setUp() {
        userMapper = Mockito.mock(SysUserMapper.class);
        userRoleMapper = Mockito.mock(SysUserRoleMapper.class);
        encoder = Mockito.mock(PasswordEncoder.class);
        when(encoder.encode(any())).thenReturn(ENCODED);
        permProvider = Mockito.mock(PermissionProvider.class);
        // 用户数校验在授权服务里；单测里按「不限」处理（maxUsers 返回 0）
        com.huisong.system.license.LicenseService license = Mockito.mock(com.huisong.system.license.LicenseService.class);
        when(license.maxUsers()).thenReturn(0);
        service = new UserServiceImpl(userMapper, userRoleMapper, encoder, permProvider, license, Mockito.mock(com.huisong.framework.security.TokenStore.class));
        init(SysUser.class, "user-test2");
        init(SysUserRole.class, "userrole-test2");
    }

    private void init(Class<?> clazz, String name) {
        if (TableInfoHelper.getTableInfo(clazz) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), name), clazz);
        }
    }

    private UserForm form(String username, String password) {
        UserForm f = new UserForm();
        f.setUsername(username);
        f.setNickname("张三");
        f.setPassword(password);
        return f;
    }

    @Test
    @DisplayName("密码太短/为空 → 400")
    void createRejectsWeakPassword() {
        BizException ex = assertThrows(BizException.class, () -> service.create(form("zhangsan", "123")));
        assertEquals(400, ex.getCode());
        verify(userMapper, never()).insert(any(SysUser.class));
    }

    @Test
    @DisplayName("账号重复（在用）→ 400")
    void createRejectsDuplicateUsername() {
        when(userMapper.selectIdByUsernameIncludingDeleted("admin")).thenReturn(5L);
        when(userMapper.selectById(5L)).thenReturn(new SysUser());
        BizException ex = assertThrows(BizException.class, () -> service.create(form("admin", "pwd-for-unit-test-01")));
        assertEquals(400, ex.getCode());
    }

    @Test
    @DisplayName("同名账号曾被逻辑删除 → 还原复用（否则撞 uk_username 报 500）")
    void createRestoresLogicallyDeletedUsername() {
        when(userMapper.selectIdByUsernameIncludingDeleted("zhangsan")).thenReturn(9L);
        when(userMapper.selectById(9L)).thenReturn(null);
        UserForm f = form("zhangsan", "abc123456");
        f.setRoleIds(List.of(2L));
        assertEquals(9L, service.create(f));
        verify(userMapper).restoreById(9L);
        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).updateById(captor.capture());
        assertEquals(ENCODED, captor.getValue().getPassword());
        verify(userRoleMapper).insert(any(SysUserRole.class));
    }

    @Test
    @DisplayName("明文密码一律加密落库，且绑角色")
    void createEncodesPasswordAndBindsRoles() {
        when(userMapper.selectIdByUsernameIncludingDeleted(any())).thenReturn(null);
        when(userMapper.insert(any(SysUser.class))).thenAnswer(inv -> {
            SysUser u = inv.getArgument(0);
            u.setId(77L);
            return 1;
        });
        UserForm f = form("zhangsan", "abc123456");
        f.setRoleIds(List.of(2L, 3L));
        assertEquals(77L, service.create(f));
        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).insert(captor.capture());
        assertEquals(ENCODED, captor.getValue().getPassword());
        assertEquals(1, captor.getValue().getStatus());
        verify(userRoleMapper, times(2)).insert(any(SysUserRole.class));
    }

    @Test
    @DisplayName("重置密码：太短拦掉，够长就加密保存")
    void resetPasswordGuardsLength() {
        when(userMapper.selectById(9L)).thenReturn(new SysUser());
        BizException ex = assertThrows(BizException.class, () -> service.resetPassword(9L, "123"));
        assertEquals(400, ex.getCode());
        service.resetPassword(9L, "pwd-for-unit-test-02");
        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).updateById(captor.capture());
        assertEquals(ENCODED, captor.getValue().getPassword());
    }

    @Test
    @DisplayName("内置超管不允许停用")
    void changeStatusRejectsDisablingBuiltinAdmin() {
        when(userMapper.selectById(1L)).thenReturn(new SysUser());
        BizException ex = assertThrows(BizException.class, () -> service.changeStatus(1L, 0));
        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("内置超管不允许删除")
    void deleteRejectsBuiltinAdmin() {
        when(userMapper.selectById(1L)).thenReturn(new SysUser());
        BizException ex = assertThrows(BizException.class, () -> service.delete(1L));
        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("不能删除当前登录账号（防把自己踢出去）")
    void deleteRejectsCurrentUser() {
        when(userMapper.selectById(9L)).thenReturn(new SysUser());
        try (MockedStatic<SecurityUtils> holder = mockStatic(SecurityUtils.class)) {
            holder.when(SecurityUtils::currentUserId).thenReturn(9L);
            BizException ex = assertThrows(BizException.class, () -> service.delete(9L));
            assertEquals(409, ex.getCode());
        }
        verify(userMapper, never()).deleteById(any(Long.class));
    }

    /* ===== 回归：2026-10-07 `PUT /system/users/{id}` 空 SET 500（移动端「分配角色」） ===== */

    @Test
    @DisplayName("分配角色（仅提交 roleIds）：不触发空 SET 更新，只绑角色")
    void updateRoleIdsOnlySkipsProfileUpdate() {
        SysUser db = new SysUser();
        db.setId(3L);
        db.setUsername("zhangsan");
        when(userMapper.selectById(3L)).thenReturn(db);
        UserForm f = new UserForm();
        f.setRoleIds(List.of(2L));
        service.update(3L, f);
        // 关键：除 id 外全为 null 时不得调用 updateById（否则生成 `UPDATE yc_sys_user  WHERE ...` → 500）
        verify(userMapper, never()).updateById(any(SysUser.class));
        verify(userRoleMapper).delete(any());
        verify(userRoleMapper, times(1)).insert(any(SysUserRole.class));
        verify(permProvider).evictCache();
    }

    @Test
    @DisplayName("没有任何可更新字段（也无 roleIds）→ 400，且不落 SQL")
    void updateWithNothingToChangeIsRejected() {
        SysUser db = new SysUser();
        db.setId(3L);
        db.setUsername("zhangsan");
        when(userMapper.selectById(3L)).thenReturn(db);
        BizException ex = assertThrows(BizException.class, () -> service.update(3L, new UserForm()));
        assertEquals(400, ex.getCode());
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    @DisplayName("资料修改仍正常走 updateById（本轮守卫不误伤）")
    void updateProfileStillUpdates() {
        SysUser db = new SysUser();
        db.setId(3L);
        db.setUsername("zhangsan");
        when(userMapper.selectById(3L)).thenReturn(db);
        UserForm f = new UserForm();
        f.setNickname("张三丰");
        service.update(3L, f);
        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).updateById(captor.capture());
        assertEquals("张三丰", captor.getValue().getNickname());
    }
}
