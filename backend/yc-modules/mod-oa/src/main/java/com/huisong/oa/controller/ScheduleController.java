package com.huisong.oa.controller;

import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.entity.OaSchedule;
import com.huisong.oa.service.ScheduleService;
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

/**
 * 日程接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/schedules")
public class ScheduleController {

    private final ScheduleService schService;

    public ScheduleController(ScheduleService schService) {
        this.schService = schService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:sch:list')")
    public R<List<OaSchedule>> range(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return R.ok(schService.range(from, to, SecurityUtils.currentUserId(), null));
    }

    @GetMapping("/day")
    @PreAuthorize("@ss.hasPermi('oa:sch:list')")
    public R<List<OaSchedule>> day(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return R.ok(schService.day(date, SecurityUtils.currentUserId(), null));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:sch:add')")
    public R<Long> save(@RequestBody OaSchedule s) {
        return R.ok(schService.save(s, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:sch:del')")
    public R<Void> remove(@PathVariable Long id) {
        schService.remove(id, SecurityUtils.currentUserId());
        return R.ok();
    }
}
