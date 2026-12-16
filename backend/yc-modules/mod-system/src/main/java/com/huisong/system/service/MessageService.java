package com.huisong.system.service;

import com.huisong.common.core.PageResult;
import com.huisong.system.entity.SysMsg;

/**
 * 站内消息。
 *
 * @author 技术线
 * @since 2026-12-10
 */
public interface MessageService {

    /** 发给某个人（业务侧调用，失败不阻断业务） */
    void send(Long userId, String title, String content, String bizType, Long bizId, String link);

    /** 我的消息（分页） */
    PageResult<SysMsg> page(Long userId, int pageNum, int pageSize, Integer readFlag);

    /** 未读数 */
    long unreadCount(Long userId);

    /** 标记已读（只能标记自己的） */
    void markRead(Long id, Long userId);

    /** 全部已读 */
    int markAllRead(Long userId);

    /**
     * 今天是否已经发过同标题消息（定时任务的幂等保护）。
     *
     * <p>扫描任务可能被手工重复触发，没有这个判断会刷出一堆重复预警。</p>
     */
    boolean existsToday(String title);
}
