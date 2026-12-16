package com.huisong.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.common.exception.BizException;
import com.huisong.framework.security.PermissionProvider;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.system.dto.MenuNode;
import com.huisong.system.entity.SysMenu;
import com.huisong.system.entity.SysRoleMenu;
import com.huisong.system.mapper.SysMenuMapper;
import com.huisong.system.mapper.SysRoleMenuMapper;
import com.huisong.system.service.MenuService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单业务实现。
 *
 * perms 是鉴权标识，改了要同步代码里的 @PreAuthorize，所以这里查重。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@Service
public class MenuServiceImpl implements MenuService {

    /** 租户开关：关闭（离线单租户版）时不返回平台管理/租户管理菜单 */
    @Value("${yc.tenant.enabled:true}")
    private boolean tenantEnabled;

    private static final Logger log = LoggerFactory.getLogger(MenuServiceImpl.class);

    private static final List<String> TYPES = Arrays.asList(
            SysMenu.TYPE_DIR, SysMenu.TYPE_MENU, SysMenu.TYPE_BUTTON);

    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    /** 菜单 perms 是鉴权标识，写完即时清权限缓存（evict-on-write） */
    private final PermissionProvider permProvider;

    public MenuServiceImpl(SysMenuMapper menuMapper, SysRoleMenuMapper roleMenuMapper,
                           PermissionProvider permProvider) {
        this.menuMapper = menuMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.permProvider = permProvider;
    }

    @Override
    public List<MenuNode> tree() {
        List<SysMenu> all = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .orderByAsc(SysMenu::getSort)
                .orderByAsc(SysMenu::getId));
        Map<Long, MenuNode> index = new HashMap<>(all.size());
        for (SysMenu menu : all) {
            index.put(menu.getId(), toNode(menu));
        }
        List<MenuNode> roots = new ArrayList<>();
        for (SysMenu menu : all) {
            MenuNode node = index.get(menu.getId());
            MenuNode parent = menu.getParentId() == null ? null : index.get(menu.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        // 目录节点无任何可见子菜单时整体隐藏（例如新模块菜单只授权给管理员），
        // 避免无权角色的菜单接口返回空目录/死菜单
        roots.removeIf(this::pruneEmptyDir);
        return roots;
    }

    private boolean pruneEmptyDir(MenuNode node) {
        if (node.getChildren() != null && !node.getChildren().isEmpty()) {
            node.getChildren().removeIf(this::pruneEmptyDir);
        }
        if (SysMenu.TYPE_DIR.equals(node.getMenuType())) {
            return node.getChildren() == null || node.getChildren().isEmpty();
        }
        return false;
    }

    @Override
    public List<MenuNode> mine() {
        Long uid = SecurityUtils.currentUserId();
        if (uid == null) {
            return new ArrayList<>();
        }
        boolean admin = permProvider.isAdmin(uid);
        java.util.Set<String> perms = admin ? java.util.Set.of() : permProvider.permissionsOf(uid);
        List<SysMenu> all = menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .eq(SysMenu::getVisible, 1)
                .in(SysMenu::getMenuType, SysMenu.TYPE_DIR, SysMenu.TYPE_MENU)
                .orderByAsc(SysMenu::getSort)
                .orderByAsc(SysMenu::getId));
        // 过滤：未配 perms 的公开可见；配了 perms 的要超管或命中
        List<SysMenu> visible = new ArrayList<>(all.size());
        for (SysMenu m : all) {
            if (!StringUtils.hasText(m.getPerms()) || admin || perms.contains(m.getPerms())) {
                visible.add(m);
            }
        }
        Map<Long, MenuNode> index = new HashMap<>(visible.size());
        for (SysMenu menu : visible) {
            index.put(menu.getId(), toNode(menu));
        }
        List<MenuNode> roots = new ArrayList<>();
        for (SysMenu menu : visible) {
            MenuNode node = index.get(menu.getId());
            MenuNode parent = menu.getParentId() == null ? null : index.get(menu.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        roots.removeIf(this::pruneEmptyDir);
        if (!tenantEnabled) {
            // 离线单租户版：隐藏平台管理（租户管理）入口
            roots.removeIf(n -> "/platform".equals(n.getPath()));
        }
        return roots;
    }

    private MenuNode toNode(SysMenu menu) {
        MenuNode node = new MenuNode();
        node.setId(menu.getId());
        node.setParentId(menu.getParentId());
        node.setMenuName(menu.getMenuName());
        node.setPath(menu.getPath());
        node.setComponent(menu.getComponent());
        node.setPerms(menu.getPerms());
        node.setMenuType(menu.getMenuType());
        node.setVisible(menu.getVisible());
        node.setSort(menu.getSort());
        return node;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(SysMenu menu) {
        if (!StringUtils.hasText(menu.getMenuName())) {
            throw new BizException(400, "菜单名称不能为空");
        }
        if (!StringUtils.hasText(menu.getMenuType()) || !TYPES.contains(menu.getMenuType())) {
            throw new BizException(400, "菜单类型只能是 M目录 / C菜单 / F按钮");
        }
        Long parentId = menu.getParentId() == null ? 0L : menu.getParentId();
        if (parentId != 0L && menuMapper.selectById(parentId) == null) {
            throw new BizException(404, "上级菜单不存在");
        }
        ensurePermsUnique(menu.getPerms(), null);
        menu.setId(null);
        menu.setParentId(parentId);
        if (menu.getVisible() == null) {
            menu.setVisible(1);
        }
        if (menu.getSort() == null) {
            menu.setSort(0);
        }
        menuMapper.insert(menu);
        permProvider.evictCache();
        log.info("新建菜单 id={} name={} perms={}", menu.getId(), menu.getMenuName(), menu.getPerms());
        return menu.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(SysMenu menu) {
        if (menu.getId() == null) {
            throw new BizException(400, "菜单 id 不能为空");
        }
        SysMenu db = menuMapper.selectById(menu.getId());
        if (db == null) {
            throw new BizException(404, "菜单不存在");
        }
        if (menu.getMenuType() != null && !TYPES.contains(menu.getMenuType())) {
            throw new BizException(400, "菜单类型只能是 M目录 / C菜单 / F按钮");
        }
        if (menu.getParentId() != null && menu.getParentId().equals(menu.getId())) {
            throw new BizException(400, "上级菜单不能是自己");
        }
        ensurePermsUnique(menu.getPerms(), menu.getId());
        menuMapper.updateById(menu);
        permProvider.evictCache();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (menuMapper.selectById(id) == null) {
            throw new BizException(404, "菜单不存在");
        }
        Long children = menuMapper.selectCount(new LambdaQueryWrapper<SysMenu>()
                .eq(SysMenu::getParentId, id));
        if (children != null && children > 0) {
            throw new BizException(409, "该菜单下有子菜单/按钮，请先删除子节点");
        }
        // 先断角色授权，避免留下指向空菜单的脏授权
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getMenuId, id));
        menuMapper.deleteById(id);
        permProvider.evictCache();
        log.info("删除菜单 id={}", id);
    }

    private void ensurePermsUnique(String perms, Long excludeId) {
        if (!StringUtils.hasText(perms)) {
            return;
        }
        LambdaQueryWrapper<SysMenu> wrapper = new LambdaQueryWrapper<SysMenu>()
                .eq(SysMenu::getPerms, perms);
        if (excludeId != null) {
            wrapper.ne(SysMenu::getId, excludeId);
        }
        Long count = menuMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BizException(400, "权限标识已存在：" + perms);
        }
    }
}
