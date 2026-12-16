package com.huisong.system.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.system.entity.SysMsg;
import com.huisong.system.service.MessageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 站内消息接口（只操作自己的消息，不存在越权）。
 *
 * @author 技术线
 * @since 2026-12-10
 */
@RestController
@RequestMapping("/api/v1/sys/messages")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping
    public R<PageResult<SysMsg>> page(@RequestParam(defaultValue = "1") int pageNum,
                                      @RequestParam(defaultValue = "20") int pageSize,
                                      @RequestParam(required = false) Integer readFlag) {
        Long uid = SecurityUtils.currentUserId();
        if (uid == null) {
            return R.fail(401, "未登录");
        }
        return R.ok(messageService.page(uid, pageNum, pageSize, readFlag));
    }

    @GetMapping("/unread-count")
    public R<Map<String, Object>> unread() {
        Long uid = SecurityUtils.currentUserId();
        long count = uid == null ? 0L : messageService.unreadCount(uid);
        return R.ok(Map.of("count", count));
    }

    @PostMapping("/{id}/read")
    public R<Void> read(@PathVariable Long id) {
        Long uid = SecurityUtils.currentUserId();
        if (uid == null) {
            return R.fail(401, "未登录");
        }
        messageService.markRead(id, uid);
        return R.ok();
    }

    @PostMapping("/read-all")
    public R<Map<String, Object>> readAll() {
        Long uid = SecurityUtils.currentUserId();
        if (uid == null) {
            return R.fail(401, "未登录");
        }
        return R.ok(Map.of("updated", messageService.markAllRead(uid)));
    }
}
