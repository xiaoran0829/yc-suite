package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.entity.OaDoc;
import com.huisong.oa.service.DocService;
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
 * 公文接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/docs")
public class DocController {

    private final DocService docService;

    public DocController(DocService docService) {
        this.docService = docService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:doc:list')")
    public R<PageResult<OaDoc>> page(@RequestParam(required = false) String title,
                                     @RequestParam(required = false) String docType,
                                     @RequestParam(required = false) Integer status,
                                     @RequestParam(defaultValue = "1") int pageNum,
                                     @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(docService.page(title, docType, status, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:doc:list')")
    public R<OaDoc> detail(@PathVariable Long id) {
        return R.ok(docService.detail(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:doc:add')")
    public R<Long> save(@RequestBody OaDoc doc) {
        return R.ok(docService.save(doc, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("@ss.hasPermi('oa:doc:add')")
    public R<Void> submit(@PathVariable Long id) {
        docService.submit(id, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/check")
    @PreAuthorize("@ss.hasPermi('oa:doc:check')")
    public R<Void> check(@PathVariable Long id) {
        docService.check(id, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/sign")
    @PreAuthorize("@ss.hasPermi('oa:doc:sign')")
    public R<Void> sign(@PathVariable Long id) {
        docService.sign(id, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/issue")
    @PreAuthorize("@ss.hasPermi('oa:doc:issue')")
    public R<Void> issue(@PathVariable Long id) {
        docService.issue(id, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("@ss.hasPermi('oa:doc:archive')")
    public R<Void> archive(@PathVariable Long id) {
        docService.archive(id, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/{id}/back")
    @PreAuthorize("@ss.hasPermi('oa:doc:back')")
    public R<Void> back(@PathVariable Long id, @RequestBody Map<String, String> body) {
        docService.back(id, body.get("reason"), SecurityUtils.currentUserId());
        return R.ok();
    }

    @GetMapping("/mine")
    public R<List<OaDoc>> mine() {
        return R.ok(docService.mine(SecurityUtils.currentUserId()));
    }
}
