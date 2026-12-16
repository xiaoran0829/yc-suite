package com.huisong.system.service;

import com.huisong.system.dto.MenuNode;
import com.huisong.system.entity.SysMenu;

import java.util.List;

/**
 * 菜单业务。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
public interface MenuService {

    List<MenuNode> tree();

    /**
     * 当前登录用户可见的菜单树（工作台应用宫格的数据源）。
     *
     * <p>与 {@link #tree()} 的区别：只返回 visible=1 的目录/菜单，且按用户权限过滤 ——
     * 菜单未配 perms 视为公开；配了 perms 则需要超管或命中权限串。
     * 这样新加一个菜单，工作台自动出现，不需要改前端注册表。</p>
     */
    List<MenuNode> mine();

    Long create(SysMenu menu);

    void update(SysMenu menu);

    void delete(Long id);
}
