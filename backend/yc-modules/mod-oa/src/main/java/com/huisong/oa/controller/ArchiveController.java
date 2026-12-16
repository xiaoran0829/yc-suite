package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.dto.ArchiveForm;
import com.huisong.oa.entity.OaArchive;
import com.huisong.oa.entity.OaArchiveBorrow;
import com.huisong.oa.entity.OaArchiveItem;
import com.huisong.oa.service.ArchiveService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * 档案接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/archives")
public class ArchiveController {

    private final ArchiveService arcService;

    public ArchiveController(ArchiveService arcService) {
        this.arcService = arcService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:arc:list')")
    public R<PageResult<OaArchive>> page(@RequestParam(required = false) String title,
                                         @RequestParam(required = false) String category,
                                         @RequestParam(required = false) Integer year,
                                         @RequestParam(required = false) Integer status,
                                         @RequestParam(defaultValue = "1") int pageNum,
                                         @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(arcService.page(title, category, year, status, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:arc:list')")
    public R<OaArchive> detail(@PathVariable Long id) {
        return R.ok(arcService.detail(id));
    }

    @GetMapping("/{id}/items")
    @PreAuthorize("@ss.hasPermi('oa:arc:list')")
    public R<List<OaArchiveItem>> items(@PathVariable Long id) {
        return R.ok(arcService.items(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:arc:add')")
    public R<Long> save(@RequestBody ArchiveForm form) {
        return R.ok(arcService.save(form.getArchive(), form.getItems(), SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:arc:edit')")
    public R<Void> remove(@PathVariable Long id) {
        arcService.remove(id);
        return R.ok();
    }

    @PostMapping("/{id}/borrow")
    @PreAuthorize("@ss.hasPermi('oa:arc:borrow')")
    public R<Long> borrow(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Integer days = body.get("days") == null ? null : Integer.parseInt(body.get("days").toString());
        String reason = body.get("reason") == null ? null : body.get("reason").toString();
        return R.ok(arcService.borrow(id, days, reason, SecurityUtils.currentUserId()));
    }

    @PostMapping("/borrows/{borrowId}/return")
    @PreAuthorize("@ss.hasPermi('oa:arc:return')")
    public R<Void> returnBack(@PathVariable Long borrowId) {
        arcService.returnBack(borrowId, SecurityUtils.currentUserId());
        return R.ok();
    }

    @GetMapping("/borrows")
    @PreAuthorize("@ss.hasPermi('oa:arc:list')")
    public R<List<OaArchiveBorrow>> borrows(@RequestParam(required = false) Long archiveId,
                                            @RequestParam(required = false) Long borrowerId,
                                            @RequestParam(required = false) Integer status) {
        return R.ok(arcService.borrows(archiveId, borrowerId, status));
    }

    @GetMapping("/borrows/overdue")
    @PreAuthorize("@ss.hasPermi('oa:arc:list')")
    public R<List<OaArchiveBorrow>> overdue() {
        return R.ok(arcService.overdueBorrows());
    }

    @PostMapping("/{id}/destroy")
    @PreAuthorize("@ss.hasPermi('oa:arc:destroy')")
    public R<Void> destroy(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        arcService.destroy(id, body == null ? null : body.get("reason"), SecurityUtils.currentUserId());
        return R.ok();
    }
}
