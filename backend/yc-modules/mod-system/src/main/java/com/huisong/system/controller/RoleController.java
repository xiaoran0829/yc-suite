package com.huisong.system.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.system.dto.RoleForm;
import com.huisong.system.dto.RoleQuery;
import com.huisong.system.entity.SysRole;
import com.huisong.system.service.RoleService;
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
import java.util.Map;

/**
 * 角色接口。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@RestController
@RequestMapping("/api/v1/system/roles")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('sys:role:list')")
    public R<PageResult<SysRole>> page(RoleQuery query) {
        return R.ok(roleService.page(query));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('sys:role:add')")
    public R<Long> create(@RequestBody RoleForm form) {
        return R.ok(roleService.create(form));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('sys:role:edit')")
    public R<Void> update(@PathVariable Long id, @RequestBody RoleForm form) {
        roleService.update(id, form);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('sys:role:remove')")
    public R<Void> delete(@PathVariable Long id) {
        roleService.delete(id);
        return R.ok();
    }

    @GetMapping("/{id}/menus")
    @PreAuthorize("@ss.hasPermi('sys:role:list')")
    public R<List<Long>> menuIds(@PathVariable Long id) {
        return R.ok(roleService.menuIdsOf(id));
    }

    @PutMapping("/{id}/menus")
    @PreAuthorize("@ss.hasPermi('sys:role:edit')")
    public R<Void> assignMenus(@PathVariable Long id, @RequestBody Map<String, List<Long>> body) {
        roleService.assignMenus(id, body == null ? null : body.get("menuIds"));
        return R.ok();
    }
}
