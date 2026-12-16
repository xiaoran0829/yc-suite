package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.entity.OaForum;
import com.huisong.oa.entity.OaForumReply;
import com.huisong.oa.service.ForumService;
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
 * 论坛接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/forum")
public class ForumController {

    private final ForumService forumService;

    public ForumController(ForumService forumService) {
        this.forumService = forumService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:forum:list')")
    public R<PageResult<OaForum>> page(@RequestParam(required = false) String keyword,
                                       @RequestParam(defaultValue = "1") int pageNum,
                                       @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(forumService.page(keyword, pageNum, pageSize));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:forum:list')")
    public R<OaForum> detail(@PathVariable Long id) {
        return R.ok(forumService.detail(id));
    }

    @GetMapping("/{id}/replies")
    @PreAuthorize("@ss.hasPermi('oa:forum:list')")
    public R<List<OaForumReply>> replies(@PathVariable Long id) {
        return R.ok(forumService.replies(id));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:forum:add')")
    public R<Long> create(@RequestBody OaForum post) {
        return R.ok(forumService.create(post, SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/reply")
    @PreAuthorize("@ss.hasPermi('oa:forum:reply')")
    public R<Long> reply(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return R.ok(forumService.reply(id, body.get("content"), SecurityUtils.currentUserId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:forum:add')")
    public R<Void> remove(@PathVariable Long id) {
        forumService.remove(id, SecurityUtils.currentUserId());
        return R.ok();
    }
}
