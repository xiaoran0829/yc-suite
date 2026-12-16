package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.entity.OaAttendance;
import com.huisong.oa.service.AttendanceService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * 考勤接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/attendance")
public class AttendanceController {

    private final AttendanceService attService;

    public AttendanceController(AttendanceService attService) {
        this.attService = attService;
    }

    /** 今日打卡状态 */
    @GetMapping("/today")
    public R<OaAttendance> today() {
        return R.ok(attService.today(SecurityUtils.currentUserId()));
    }

    @PostMapping("/check-in")
    @PreAuthorize("@ss.hasPermi('oa:att:check')")
    public R<OaAttendance> checkIn(@RequestBody(required = false) Map<String, Object> body) {
        Long deptId = body == null || body.get("deptId") == null
                ? null : Long.valueOf(body.get("deptId").toString());
        return R.ok(attService.checkIn(SecurityUtils.currentUserId(), deptId));
    }

    @PostMapping("/check-out")
    @PreAuthorize("@ss.hasPermi('oa:att:check')")
    public R<OaAttendance> checkOut() {
        return R.ok(attService.checkOut(SecurityUtils.currentUserId()));
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:att:list')")
    public R<PageResult<OaAttendance>> page(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(attService.page(userId, deptId, from, to, pageNum, pageSize));
    }

    @GetMapping("/stat")
    @PreAuthorize("@ss.hasPermi('oa:att:stat')")
    public R<List<Map<String, Object>>> stat(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long deptId) {
        return R.ok(attService.stat(from, to, deptId));
    }

    @PostMapping("/{id}/fix")
    @PreAuthorize("@ss.hasPermi('oa:att:fix')")
    public R<Void> fix(@PathVariable Long id, @RequestBody Map<String, String> body) {
        attService.fix(id, body.get("status"), body.get("remark"), SecurityUtils.currentUserId());
        return R.ok();
    }
}
