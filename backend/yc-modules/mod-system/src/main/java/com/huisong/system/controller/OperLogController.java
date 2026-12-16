package com.huisong.system.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.system.dto.OperLogQuery;
import com.huisong.system.entity.SysOperLog;
import com.huisong.system.service.OperLogService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志接口。
 *
 * @author 老周
 * @since 2026-10-06
 */
@RestController
@RequestMapping("/api/v1/system/logs")
public class OperLogController {

    private final OperLogService operLogService;

    public OperLogController(OperLogService operLogService) {
        this.operLogService = operLogService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('sys:log:list')")
    public R<PageResult<SysOperLog>> page(OperLogQuery query) {
        return R.ok(operLogService.page(query));
    }

    /** 日志概览（今日条数、失败数、活跃模块、近 7 天趋势） */
    @GetMapping("/stat")
    @PreAuthorize("@ss.hasPermi('sys:log:list')")
    public R<java.util.Map<String, Object>> stat() {
        return R.ok(operLogService.stat());
    }

    /**
     * 清理历史日志。beforeDays 默认 90，最小 1（防误删全表）。
     */
    @DeleteMapping
    @PreAuthorize("@ss.hasPermi('sys:log:remove')")
    public R<Integer> clean(@RequestParam(defaultValue = "90") int beforeDays) {
        return R.ok(operLogService.cleanBefore(beforeDays));
    }
}
