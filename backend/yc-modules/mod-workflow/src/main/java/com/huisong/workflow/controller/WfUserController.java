package com.huisong.workflow.controller;

import com.huisong.common.core.R;
import com.huisong.workflow.dto.DeptOption;
import com.huisong.workflow.dto.UserOption;
import com.huisong.workflow.service.WfUserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 转办选人的只读接口（PC/移动共用）。
 *
 * 权限沿用现有转办权限 {@code wf:task:transfer}——能转办的人才能查人，
 * 不新增权限种子（本轮零迁移）。
 *
 * @author 老周
 * @since 2026-10-07
 */
@RestController
@RequestMapping("/api/v1/wf")
public class WfUserController {

    private final WfUserService wfUserService;

    public WfUserController(WfUserService wfUserService) {
        this.wfUserService = wfUserService;
    }

    /**
     * 模糊搜索可选人员。
     * GET /api/v1/wf/users/options?keyword=&deptId=&limit=
     */
    @GetMapping("/users/options")
    @PreAuthorize("@ss.hasPermi('wf:task:transfer')")
    public R<List<UserOption>> userOptions(@RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) Long deptId,
                                           @RequestParam(required = false) Integer limit) {
        return R.ok(wfUserService.searchUserOptions(keyword, deptId, limit, currentUserId()));
    }

    /** 全部启用部门（扁平列表）。GET /api/v1/wf/depts */
    @GetMapping("/depts")
    @PreAuthorize("@ss.hasPermi('wf:task:transfer')")
    public R<List<DeptOption>> depts() {
        return R.ok(wfUserService.listDeptOptions());
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? null : (Long) auth.getPrincipal();
    }
}
