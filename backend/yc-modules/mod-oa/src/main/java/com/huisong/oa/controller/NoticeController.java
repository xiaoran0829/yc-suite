package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.oa.dto.NoticeQuery;
import com.huisong.oa.entity.OaNotice;
import com.huisong.oa.service.NoticeService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 公告通知接口。
 *
 * @author 小林
 * @since 2026-10-18
 */
@RestController
@RequestMapping("/api/v1/oa/notices")
public class NoticeController {

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:notice:list')")
    public R<PageResult<OaNotice>> page(NoticeQuery query) {
        return R.ok(noticeService.pageNotices(query));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:notice:query')")
    public R<OaNotice> detail(@PathVariable Long id) {
        return R.ok(noticeService.getDetail(id, currentUserId()));
    }

    @GetMapping("/{id}/read-count")
    @PreAuthorize("@ss.hasPermi('oa:notice:query')")
    public R<Long> readCount(@PathVariable Long id) {
        return R.ok(noticeService.readCount(id));
    }

    /** 标记当前登录人已读，重复调用不重复计数 */
    @PostMapping("/{id}/read")
    @PreAuthorize("@ss.hasPermi('oa:notice:query')")
    public R<Long> markRead(@PathVariable Long id) {
        return R.ok(noticeService.markRead(id, currentUserId()));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:notice:add')")
    public R<Long> create(@RequestBody OaNotice notice) {
        return R.ok(noticeService.create(notice));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:notice:edit')")
    public R<Void> update(@PathVariable Long id, @RequestBody OaNotice notice) {
        notice.setId(id);
        noticeService.update(notice);
        return R.ok();
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("@ss.hasPermi('oa:notice:publish')")
    public R<Void> publish(@PathVariable Long id) {
        noticeService.publish(id);
        return R.ok();
    }

    @PostMapping("/{id}/revoke")
    @PreAuthorize("@ss.hasPermi('oa:notice:publish')")
    public R<Void> revoke(@PathVariable Long id) {
        noticeService.revoke(id);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:notice:remove')")
    public R<Void> delete(@PathVariable Long id) {
        noticeService.delete(id);
        return R.ok();
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth == null || !(auth.getPrincipal() instanceof Long)) ? null : (Long) auth.getPrincipal();
    }
}
