package com.huisong.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.constant.CommonConstants;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.framework.security.PermissionProvider;
import com.huisong.system.dto.RoleForm;
import com.huisong.system.dto.RoleQuery;
import com.huisong.system.entity.SysRole;
import com.huisong.system.entity.SysRoleMenu;
import com.huisong.system.entity.SysUserRole;
import com.huisong.system.mapper.SysRoleMapper;
import com.huisong.system.mapper.SysRoleMenuMapper;
import com.huisong.system.mapper.SysUserRoleMapper;
import com.huisong.system.service.RoleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 角色业务实现。
 *
 * 超管角色（role_key=admin）是权限直通的口子：不允许改、不允许删、
 * 不允许被重设菜单——否则可能把唯一的后门锁死。这条在 P03 权限落地时同样依赖。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@Service
public class RoleServiceImpl implements RoleService {

    private static final Logger log = LoggerFactory.getLogger(RoleServiceImpl.class);

    private static final int SCOPE_MIN = 1;
    private static final int SCOPE_MAX = 5;

    private final SysRoleMapper roleMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysUserRoleMapper userRoleMapper;
    /** 授权数据写完后即时清权限缓存（evict-on-write），免得改完还要等 TTL */
    private final PermissionProvider permProvider;

    public RoleServiceImpl(SysRoleMapper roleMapper, SysRoleMenuMapper roleMenuMapper,
                           SysUserRoleMapper userRoleMapper, PermissionProvider permProvider) {
        this.roleMapper = roleMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.userRoleMapper = userRoleMapper;
        this.permProvider = permProvider;
    }

    @Override
    public PageResult<SysRole> page(RoleQuery query) {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.and(w -> w.like(SysRole::getRoleName, query.getKeyword())
                    .or().like(SysRole::getRoleKey, query.getKeyword()));
        }
        if (query.getStatus() != null) {
            wrapper.eq(SysRole::getStatus, query.getStatus());
        }
        wrapper.orderByAsc(SysRole::getSort).orderByAsc(SysRole::getId);
        Page<SysRole> page = roleMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), page.getRecords());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(RoleForm form) {
        if (!StringUtils.hasText(form.getRoleName())) {
            throw new BizException(400, "角色名称不能为空");
        }
        if (!StringUtils.hasText(form.getRoleKey())) {
            throw new BizException(400, "权限字符不能为空");
        }
        ensureKeyUnique(form.getRoleKey(), null);
        SysRole role = new SysRole();
        role.setRoleName(form.getRoleName());
        role.setRoleKey(form.getRoleKey());
        role.setDataScope(validScope(form.getDataScope()));
        role.setSort(form.getSort() == null ? 0 : form.getSort());
        role.setStatus(form.getStatus() == null ? CommonConstants.STATUS_ENABLED : form.getStatus());
        role.setTenantId(CommonConstants.DEFAULT_TENANT);
        // 同用户：逻辑删除的行还占着 uk_role_key，先找出历史行，在用的报错、已删的还原
        Long existingId = roleMapper.selectIdByRoleKeyIncludingDeleted(form.getRoleKey());
        if (existingId != null) {
            if (roleMapper.selectById(existingId) != null) {
                throw new BizException(400, "权限字符已存在：" + form.getRoleKey());
            }
            roleMapper.restoreById(existingId);
            role.setId(existingId);
            roleMapper.updateById(role);
            assignMenus(existingId, form.getMenuIds());
            permProvider.evictCache();
            log.info("还原已删除角色 id={} key={}", existingId, role.getRoleKey());
            return existingId;
        }
        roleMapper.insert(role);
        if (form.getMenuIds() != null) {
            assignMenus(role.getId(), form.getMenuIds());
        }
        permProvider.evictCache();
        log.info("新建角色 id={} key={}", role.getId(), role.getRoleKey());
        return role.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, RoleForm form) {
        SysRole db = requireRole(id);
        if (SysRole.ADMIN_KEY.equals(db.getRoleKey())) {
            throw new BizException(409, "超管角色不允许修改");
        }
        SysRole role = new SysRole();
        role.setId(id);
        role.setRoleName(form.getRoleName());
        if (StringUtils.hasText(form.getRoleKey()) && !form.getRoleKey().equals(db.getRoleKey())) {
            ensureKeyUnique(form.getRoleKey(), id);
            role.setRoleKey(form.getRoleKey());
        }
        if (form.getDataScope() != null) {
            role.setDataScope(validScope(form.getDataScope()));
        }
        role.setSort(form.getSort());
        role.setStatus(form.getStatus());
        roleMapper.updateById(role);
        if (form.getMenuIds() != null) {
            assignMenus(id, form.getMenuIds());
        }
        permProvider.evictCache();
        log.info("修改角色 id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysRole db = requireRole(id);
        if (SysRole.ADMIN_KEY.equals(db.getRoleKey())) {
            throw new BizException(409, "超管角色不允许删除");
        }
        Long bound = userRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getRoleId, id));
        if (bound != null && bound > 0) {
            throw new BizException(409, "该角色已分配给用户，请先取消分配");
        }
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, id));
        roleMapper.deleteById(id);
        permProvider.evictCache();
        log.info("删除角色 id={}", id);
    }

    @Override
    public List<Long> menuIdsOf(Long roleId) {
        requireRole(roleId);
        return roleMenuMapper.selectMenuIdsByRoleId(roleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignMenus(Long roleId, List<Long> menuIds) {
        SysRole db = requireRole(roleId);
        if (SysRole.ADMIN_KEY.equals(db.getRoleKey())) {
            throw new BizException(409, "超管角色不需要（也不允许）单独授权");
        }
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, roleId));
        if (menuIds != null) {
            for (Long menuId : menuIds) {
                if (menuId != null) {
                    roleMenuMapper.insert(new SysRoleMenu(roleId, menuId));
                }
            }
        }
        // 授权变更立刻生效：清缓存（本方法也会被 create/update 内部调用）
        permProvider.evictCache();
        log.info("重设角色菜单授权 roleId={} count={}", roleId, menuIds == null ? 0 : menuIds.size());
    }

    private SysRole requireRole(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BizException(404, "角色不存在");
        }
        return role;
    }

    private void ensureKeyUnique(String roleKey, Long excludeId) {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleKey, roleKey);
        if (excludeId != null) {
            wrapper.ne(SysRole::getId, excludeId);
        }
        Long count = roleMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BizException(400, "权限字符已存在：" + roleKey);
        }
    }

    private int validScope(Integer scope) {
        if (scope == null) {
            return SysRole.SCOPE_DEPT;
        }
        if (scope < SCOPE_MIN || scope > SCOPE_MAX) {
            throw new BizException(400, "数据范围取值非法（1~5）");
        }
        return scope;
    }
}
