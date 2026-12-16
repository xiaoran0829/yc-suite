package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.entity.OaKbCategory;
import com.huisong.oa.entity.OaKbDoc;
import com.huisong.oa.service.KbService;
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

/**
 * 知识库接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/kb")
public class KbController {

    private final KbService kbService;

    public KbController(KbService kbService) {
        this.kbService = kbService;
    }

    @GetMapping("/categories")
    public R<List<OaKbCategory>> categories() {
        return R.ok(kbService.categories());
    }

    @PostMapping("/categories")
    @PreAuthorize("@ss.hasPermi('oa:kb:cat')")
    public R<Long> saveCategory(@RequestBody OaKbCategory cat) {
        return R.ok(kbService.saveCategory(cat));
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:kb:list')")
    public R<PageResult<OaKbDoc>> page(@RequestParam(required = false) Long categoryId,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(defaultValue = "1") int pageNum,
                                       @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(kbService.page(categoryId, keyword, SecurityUtils.currentUserId(),
                null, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:kb:list')")
    public R<OaKbDoc> detail(@PathVariable Long id) {
        return R.ok(kbService.detail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:kb:add')")
    public R<Long> save(@RequestBody OaKbDoc doc) {
        return R.ok(kbService.save(doc, SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:kb:del')")
    public R<Void> remove(@PathVariable Long id) {
        kbService.remove(id, SecurityUtils.currentUserId());
        return R.ok();
    }
}
