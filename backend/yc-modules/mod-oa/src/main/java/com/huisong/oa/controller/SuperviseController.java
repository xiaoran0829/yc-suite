package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.entity.OaSupervise;
import com.huisong.oa.entity.OaSuperviseLog;
import com.huisong.oa.service.SuperviseService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 督查督办接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/supervise")
public class SuperviseController {

    private final SuperviseService spService;

    public SuperviseController(SuperviseService spService) {
        this.spService = spService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:sp:list')")
    public R<PageResult<OaSupervise>> page(@RequestParam(required = false) String title,
                                           @RequestParam(required = false) Integer status,
                                           @RequestParam(required = false) Long ownerId,
                                           @RequestParam(required = false) Boolean overdueOnly,
                                           @RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(spService.page(title, status, ownerId, overdueOnly, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:sp:list')")
    public R<OaSupervise> detail(@PathVariable Long id) {
        return R.ok(spService.detail(id));
    }

    @GetMapping("/{id}/logs")
    @PreAuthorize("@ss.hasPermi('oa:sp:list')")
    public R<List<OaSuperviseLog>> logs(@PathVariable Long id) {
        return R.ok(spService.logs(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:sp:add')")
    public R<Long> create(@RequestBody OaSupervise sp) {
        return R.ok(spService.create(sp, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/progress")
    @PreAuthorize("@ss.hasPermi('oa:sp:progress')")
    public R<Void> progress(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        int p = body.get("progress") == null ? 0 : Integer.parseInt(body.get("progress").toString());
        String note = body.get("note") == null ? null : body.get("note").toString();
        spService.updateProgress(id, p, note, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/urge")
    @PreAuthorize("@ss.hasPermi('oa:sp:urge')")
    public R<Void> urge(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        spService.urge(id, body == null ? null : body.get("note"), SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/finish")
    @PreAuthorize("@ss.hasPermi('oa:sp:finish')")
    public R<Void> finish(@PathVariable Long id, @RequestBody Map<String, String> body) {
        spService.finish(id, body.get("result"), SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@ss.hasPermi('oa:sp:cancel')")
    public R<Void> cancel(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        spService.cancel(id, body == null ? null : body.get("reason"), SecurityUtils.currentUserId());
        return R.ok();
    }

    @GetMapping("/mine")
    public R<List<OaSupervise>> mine() {
        return R.ok(spService.mine(SecurityUtils.currentUserId()));
    }

    @GetMapping("/overview")
    @PreAuthorize("@ss.hasPermi('oa:sp:list')")
    public R<Map<String, Object>> overview() {
        return R.ok(spService.overview());
    }
}
