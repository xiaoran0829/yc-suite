package com.huisong.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.constant.CommonConstants;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.framework.security.PermissionProvider;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.system.dto.UserForm;
import com.huisong.system.dto.UserQuery;
import com.huisong.system.entity.SysUser;
import com.huisong.system.entity.SysUserRole;
import com.huisong.system.mapper.SysUserMapper;
import com.huisong.system.mapper.SysUserRoleMapper;
import com.huisong.system.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 用户业务实现。
 *
 * 三条保护线：内置超管（id=1）不能被停用/删除；不能删除当前登录账号（防自己把自己踢出去）；
 * 密码只在新增/重置两个口子进来，且一律服务端 BCrypt，列表/详情不回显。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@Service
public class UserServiceImpl implements UserService {

    private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);

    /** 内置超管账号 id，与初始数据一致 */
    private static final long BUILTIN_ADMIN_ID = 1L;

    private static final int PASSWORD_MIN = 6;

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    /** 用户-角色关系写完后即时清权限缓存（evict-on-write） */
    private final PermissionProvider permProvider;

    private final com.huisong.system.license.LicenseService licenseService;
    private final com.huisong.framework.security.TokenStore tokenStore;

    public UserServiceImpl(SysUserMapper userMapper, SysUserRoleMapper userRoleMapper,
                           PasswordEncoder passwordEncoder, PermissionProvider permProvider,
                           com.huisong.system.license.LicenseService licenseService,
                           com.huisong.framework.security.TokenStore tokenStore) {
        this.userMapper = userMapper;
        this.userRoleMapper = userRoleMapper;
        this.passwordEncoder = passwordEncoder;
        this.permProvider = permProvider;
        this.licenseService = licenseService;
        this.tokenStore = tokenStore;
    }

    @Override
    public PageResult<SysUser> page(UserQuery query) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.and(w -> w.like(SysUser::getUsername, query.getKeyword())
                    .or().like(SysUser::getNickname, query.getKeyword()));
        }
        if (query.getDeptId() != null) {
            wrapper.eq(SysUser::getDeptId, query.getDeptId());
        }
        if (query.getStatus() != null) {
            wrapper.eq(SysUser::getStatus, query.getStatus());
        }
        wrapper.orderByDesc(SysUser::getCreateTime).orderByDesc(SysUser::getId);
        Page<SysUser> page = userMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        page.getRecords().forEach(u -> u.setPassword(null));
        return PageResult.of(page.getTotal(), query.getPageNum(), query.getPageSize(), page.getRecords());
    }

    @Override
    public SysUser getDetail(Long id) {
        SysUser user = requireUser(id);
        user.setPassword(null);
        return user;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(UserForm form) {
        assertUserQuota();
        if (!StringUtils.hasText(form.getUsername())) {
            throw new BizException(400, "登录账号不能为空");
        }
        if (!StringUtils.hasText(form.getNickname())) {
            throw new BizException(400, "姓名不能为空");
        }
        if (!StringUtils.hasText(form.getPassword()) || form.getPassword().length() < PASSWORD_MIN) {
            throw new BizException(400, "密码不能为空且长度至少 " + PASSWORD_MIN + " 位");
        }
        SysUser user = new SysUser();
        user.setDeptId(form.getDeptId());
        user.setUsername(form.getUsername());
        user.setNickname(form.getNickname());
        user.setPassword(passwordEncoder.encode(form.getPassword()));
        user.setMobile(form.getMobile());
        user.setEmail(form.getEmail());
        user.setWecomUserId(form.getWecomUserId());
        user.setStatus(form.getStatus() == null ? CommonConstants.STATUS_ENABLED : form.getStatus());
        user.setTenantId(CommonConstants.DEFAULT_TENANT);
        // 逻辑删除的行还占着 uk_username，直接 insert 会撞唯一键报 500。
        // 所以在用的 → 友好报错；已删的 → 还原复用（否则这个账号名就永久废了）。
        Long existingId = userMapper.selectIdByUsernameIncludingDeleted(form.getUsername());
        if (existingId != null) {
            if (userMapper.selectById(existingId) != null) {
                throw new BizException(400, "登录账号已存在：" + form.getUsername());
            }
            userMapper.restoreById(existingId);
            user.setId(existingId);
            userMapper.updateById(user);
            bindRoles(existingId, form.getRoleIds());
            permProvider.evictCache();
            log.info("还原已删除用户 id={} username={}", existingId, form.getUsername());
            return existingId;
        }
        userMapper.insert(user);
        bindRoles(user.getId(), form.getRoleIds());
        permProvider.evictCache();
        log.info("新建用户 id={} username={}", user.getId(), user.getUsername());
        return user.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, UserForm form) {
        SysUser db = requireUser(id);
        if (form == null) {
            throw new BizException(400, "请求体不能为空");
        }
        SysUser user = new SysUser();
        user.setId(id);
        user.setDeptId(form.getDeptId());
        user.setNickname(form.getNickname());
        user.setMobile(form.getMobile());
        user.setEmail(form.getEmail());
        user.setWecomUserId(form.getWecomUserId());
        // 内置超管不允许被停用（改其他资料可以）
        if (id == BUILTIN_ADMIN_ID) {
            user.setStatus(null);
        } else {
            user.setStatus(form.getStatus());
        }
        // username 不允许改（登录凭据），password 走专门接口
        //
        // 【守卫 · 2026-10-07 修 500】updateById 会忽略 null 字段；若本次除 id 外全为 null
        //（典型：仅提交 roleIds 的「分配角色」请求），拼出的 SQL 是
        //  `UPDATE yc_sys_user  WHERE id=? AND del_flag=0` —— SET 子句为空 → BadSqlGrammarException → 500。
        //  故：无资料变更时跳过该 update，只做角色绑定；两者皆空直接 400。
        boolean profileChange = user.getDeptId() != null || user.getNickname() != null
                || user.getMobile() != null || user.getEmail() != null || user.getStatus() != null;
        if (profileChange) {
            userMapper.updateById(user);
        }
        if (form.getRoleIds() != null) {
            bindRoles(id, form.getRoleIds());
        }
        if (!profileChange && form.getRoleIds() == null) {
            throw new BizException(400, "无可更新字段");
        }
        permProvider.evictCache();
        log.info("修改用户 id={} db={} profileChange={} rolesChanged={}", id, db.getUsername(), profileChange,
                form.getRoleIds() != null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysUser db = requireUser(id);
        if (id == BUILTIN_ADMIN_ID) {
            throw new BizException(409, "内置超管账号不允许删除");
        }
        Long current = SecurityUtils.currentUserId();
        if (current != null && current == id) {
            throw new BizException(409, "不能删除当前登录账号");
        }
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
        userMapper.deleteById(id);
        permProvider.evictCache();
        log.info("删除用户 id={} username={}", id, db.getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long id, String rawPassword) {
        requireUser(id);
        if (!StringUtils.hasText(rawPassword) || rawPassword.length() < PASSWORD_MIN) {
            throw new BizException(400, "密码长度至少 " + PASSWORD_MIN + " 位");
        }
        SysUser user = new SysUser();
        user.setId(id);
        user.setPassword(passwordEncoder.encode(rawPassword));
        userMapper.updateById(user);
        // 改密后让该用户所有旧 token 立刻失效（否则被改密说明密码可能已泄露，旧会话仍能用）
        tokenStore.kick(id);
        log.info("重置用户密码 id={}（旧会话已强制下线）", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, Integer status) {
        requireUser(id);
        if (status == null || (status != CommonConstants.STATUS_ENABLED && status != CommonConstants.STATUS_DISABLED)) {
            throw new BizException(400, "状态只能是 0停用 / 1正常");
        }
        if (id == BUILTIN_ADMIN_ID && status == CommonConstants.STATUS_DISABLED) {
            throw new BizException(409, "内置超管账号不允许停用");
        }
        SysUser user = new SysUser();
        user.setId(id);
        user.setStatus(status);
        userMapper.updateById(user);
        if (status == CommonConstants.STATUS_DISABLED) {
            // 停用必须立刻踢下线：否则已签发的 access 直到过期都能调接口
            tokenStore.kick(id);
        }
        log.info("切换用户状态 id={} status={}", id, status);
    }

    @Override
    public List<Long> roleIdsOf(Long userId) {
        requireUser(userId);
        return userRoleMapper.selectRoleIdsByUserId(userId);
    }

    private void bindRoles(Long userId, List<Long> roleIds) {
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        if (roleIds == null) {
            return;
        }
        for (Long roleId : roleIds) {
            if (roleId != null) {
                userRoleMapper.insert(new SysUserRole(userId, roleId));
            }
        }
    }

    private SysUser requireUser(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        return user;
    }


    /** 用户数授权校验：社区版 20 人，专业版按 license.maxUsers，0 为不限 */
    private void assertUserQuota() {
        int max = licenseService.maxUsers();
        if (max <= 0) {
            return;
        }
        Long count = userMapper.selectCount(null);
        if (count != null && count >= max) {
            throw new BizException(403, "已达授权用户上限（" + max + " 人）：请联系厂商升级授权");
        }
    }
}
