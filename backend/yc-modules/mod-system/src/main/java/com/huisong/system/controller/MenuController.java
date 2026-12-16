package com.huisong.system.controller;

import com.huisong.common.core.R;
import com.huisong.system.dto.MenuNode;
import com.huisong.system.entity.SysMenu;
import com.huisong.system.service.MenuService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 菜单接口。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@RestController
@RequestMapping("/api/v1/system/menus")
public class MenuController {

    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    @GetMapping("/tree")
    @PreAuthorize("@ss.hasPermi('sys:menu:list')")
    public R<List<MenuNode>> tree() {
        return R.ok(menuService.tree());
    }

    /**
     * 当前用户可见菜单（工作台应用宫格）。登录即可访问，不需要菜单管理权限。
     */
    @GetMapping("/mine")
    public R<List<MenuNode>> mine() {
        return R.ok(menuService.mine());
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('sys:menu:add')")
    public R<Long> create(@RequestBody SysMenu menu) {
        return R.ok(menuService.create(menu));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('sys:menu:edit')")
    public R<Void> update(@PathVariable Long id, @RequestBody SysMenu menu) {
        menu.setId(id);
        menuService.update(menu);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('sys:menu:remove')")
    public R<Void> delete(@PathVariable Long id) {
        menuService.delete(id);
        return R.ok();
    }
}
