package com.huisong.system.controller;

import com.huisong.common.core.R;
import com.huisong.system.dto.DeptNode;
import com.huisong.system.entity.SysDept;
import com.huisong.system.service.DeptService;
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
 * 部门接口。
 *
 * @author 技术主管
 * @since 2026-10-05
 */
@RestController
@RequestMapping("/api/v1/system/depts")
public class DeptController {

    private final DeptService deptService;

    public DeptController(DeptService deptService) {
        this.deptService = deptService;
    }

    @GetMapping("/tree")
    @PreAuthorize("@ss.hasPermi('sys:dept:list')")
    public R<List<DeptNode>> tree() {
        return R.ok(deptService.tree());
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('sys:dept:add')")
    public R<Long> create(@RequestBody SysDept dept) {
        return R.ok(deptService.create(dept));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('sys:dept:edit')")
    public R<Void> update(@PathVariable Long id, @RequestBody SysDept dept) {
        dept.setId(id);
        deptService.update(dept);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('sys:dept:remove')")
    public R<Void> delete(@PathVariable Long id) {
        deptService.delete(id);
        return R.ok();
    }
}
