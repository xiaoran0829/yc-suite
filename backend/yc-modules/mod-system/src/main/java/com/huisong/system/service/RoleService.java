package com.huisong.system.service;

import com.huisong.common.core.PageResult;
import com.huisong.system.dto.RoleForm;
import com.huisong.system.dto.RoleQuery;
import com.huisong.system.entity.SysRole;

import java.util.List;

/**
 * 角色业务。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
public interface RoleService {

    PageResult<SysRole> page(RoleQuery query);

    Long create(RoleForm form);

    void update(Long id, RoleForm form);

    void delete(Long id);

    /** 角色已授权菜单 id */
    List<Long> menuIdsOf(Long roleId);

    /** 重设角色菜单授权（全量覆盖） */
    void assignMenus(Long roleId, List<Long> menuIds);
}
