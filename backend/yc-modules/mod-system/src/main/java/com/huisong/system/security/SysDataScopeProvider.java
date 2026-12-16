package com.huisong.system.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.framework.datascope.DataScopeProvider;
import com.huisong.system.entity.SysDept;
import com.huisong.system.entity.SysUser;
import com.huisong.system.mapper.SysDeptMapper;
import com.huisong.system.mapper.SysPermissionMapper;
import com.huisong.system.mapper.SysRoleDeptMapper;
import com.huisong.system.mapper.SysRoleMapper;
import com.huisong.system.mapper.SysUserMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 数据权限数据源（平台域实现）。
 *
 * 数据来源：yc_sys_user_role → yc_sys_role.data_scope / yc_sys_role_dept；
 * 部门下级用「一次取全表 + 内存 BFS」算，避免在拼接 SQL 里塞递归 CTE
 * （M1 基线 yc_sys_dept 没有 ancestors 列，见 PERMISSION-MATRIX §5 实现说明）。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@Component
public class SysDataScopeProvider implements DataScopeProvider {

    private final SysPermissionMapper permissionMapper;
    private final SysRoleMapper roleMapper;
    private final SysRoleDeptMapper roleDeptMapper;
    private final SysUserMapper userMapper;
    private final SysDeptMapper deptMapper;

    public SysDataScopeProvider(SysPermissionMapper permissionMapper,
                                SysRoleMapper roleMapper,
                                SysRoleDeptMapper roleDeptMapper,
                                SysUserMapper userMapper,
                                SysDeptMapper deptMapper) {
        this.permissionMapper = permissionMapper;
        this.roleMapper = roleMapper;
        this.roleDeptMapper = roleDeptMapper;
        this.userMapper = userMapper;
        this.deptMapper = deptMapper;
    }

    @Override
    public boolean isAdmin(Long userId) {
        return userId != null && permissionMapper.countAdminRole(userId) > 0;
    }

    @Override
    public List<Integer> dataScopesOf(Long userId) {
        if (userId == null) {
            return List.of();
        }
        List<Integer> scopes = roleMapper.selectDataScopesByUserId(userId);
        return scopes == null ? List.of() : scopes;
    }

    @Override
    public Long deptIdOf(Long userId) {
        if (userId == null) {
            return null;
        }
        SysUser user = userMapper.selectById(userId);
        return user == null ? null : user.getDeptId();
    }

    @Override
    public Set<Long> deptAndDescendantIdsOf(Long deptId) {
        if (deptId == null) {
            return Set.of();
        }
        List<SysDept> all = deptMapper.selectList(new LambdaQueryWrapper<SysDept>());
        if (all == null || all.isEmpty()) {
            return Set.of();
        }
        Map<Long, List<Long>> children = new HashMap<>();
        Set<Long> exists = new HashSet<>();
        for (SysDept dept : all) {
            if (dept.getId() == null) {
                continue;
            }
            exists.add(dept.getId());
            Long parent = dept.getParentId();
            children.computeIfAbsent(parent == null ? 0L : parent, k -> new ArrayList<>()).add(dept.getId());
        }
        if (!exists.contains(deptId)) {
            return Set.of();
        }
        Set<Long> result = new LinkedHashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(deptId);
        while (!queue.isEmpty()) {
            Long current = queue.poll();
            if (!result.add(current)) {
                // 数据异常成环时兜底，防死循环
                continue;
            }
            List<Long> kids = children.get(current);
            if (kids != null) {
                queue.addAll(kids);
            }
        }
        return result;
    }

    @Override
    public Set<Long> customDeptIdsOf(Long userId) {
        if (userId == null) {
            return Set.of();
        }
        List<Long> ids = roleDeptMapper.selectDeptIdsByUserId(userId);
        if (ids == null || ids.isEmpty()) {
            return Set.of();
        }
        Set<Long> result = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null) {
                result.add(id);
            }
        }
        return result;
    }
}
