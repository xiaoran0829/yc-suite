package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.entity.OaDuty;
import com.huisong.oa.entity.OaDutyLog;
import com.huisong.oa.service.DutyService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 值班接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/duties")
public class DutyController {

    private final DutyService dutyService;

    public DutyController(DutyService dutyService) {
        this.dutyService = dutyService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:duty:list')")
    public R<PageResult<OaDuty>> page(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(dutyService.page(from, to, userId, status, pageNum, pageSize));
    }

    @GetMapping("/mine")
    public R<List<OaDuty>> mine() {
        return R.ok(dutyService.mine(SecurityUtils.currentUserId()));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:duty:add')")
    public R<Long> save(@RequestBody OaDuty duty) {
        return R.ok(dutyService.save(duty, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/swap")
    @PreAuthorize("@ss.hasPermi('oa:duty:swap')")
    public R<Void> swap(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long newUserId = body.get("newUserId") == null ? null : Long.valueOf(body.get("newUserId").toString());
        dutyService.swap(id, newUserId, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/handover")
    @PreAuthorize("@ss.hasPermi('oa:duty:handover')")
    public R<Void> handover(@PathVariable Long id, @RequestBody Map<String, String> body) {
        dutyService.handover(id, body.get("handover"), SecurityUtils.currentUserId());
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:duty:add')")
    public R<Void> remove(@PathVariable Long id) {
        dutyService.remove(id);
        return R.ok();
    }

    @GetMapping("/logs")
    @PreAuthorize("@ss.hasPermi('oa:duty:log')")
    public R<List<OaDutyLog>> logs(@RequestParam(required = false) Long dutyId,
                                   @RequestParam(required = false)
                                   @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                   @RequestParam(defaultValue = "50") int limit) {
        return R.ok(dutyService.logs(dutyId, date, limit));
    }

    @PostMapping("/logs")
    @PreAuthorize("@ss.hasPermi('oa:duty:log')")
    public R<Long> addLog(@RequestBody OaDutyLog log) {
        return R.ok(dutyService.addLog(log, SecurityUtils.currentUserId()));
    }

    @GetMapping("/stat")
    @PreAuthorize("@ss.hasPermi('oa:duty:list')")
    public R<List<Map<String, Object>>> stat(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(dutyService.stat(from, to));
    }
}
