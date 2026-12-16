package com.huisong.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.system.entity.SysMsg;
import com.huisong.system.mapper.SysMsgMapper;
import com.huisong.system.service.MessagePushService;
import com.huisong.system.service.MessageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 站内消息实现。
 *
 * <p>发送接口刻意不抛异常：消息发不出去不能把业务（审批、合同）连带打回。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Service
public class MessageServiceImpl implements MessageService {

    private static final Logger log = LoggerFactory.getLogger(MessageServiceImpl.class);

    private static final int MAX_TITLE = 200;
    private static final int MAX_CONTENT = 1000;

    private final SysMsgMapper msgMapper;
    private final MessagePushService pushService;

    public MessageServiceImpl(SysMsgMapper msgMapper, MessagePushService pushService) {
        this.msgMapper = msgMapper;
        this.pushService = pushService;
    }

    @Override
    public void send(Long userId, String title, String content, String bizType, Long bizId, String link) {
        if (userId == null) {
            return;
        }
        try {
            SysMsg msg = new SysMsg();
            msg.setUserId(userId);
            msg.setTitle(cut(title, MAX_TITLE));
            msg.setContent(cut(content, MAX_CONTENT));
            msg.setBizType(bizType);
            msg.setBizId(bizId);
            msg.setLink(link);
            msg.setReadFlag(0);
            msg.setCreateTime(LocalDateTime.now());
            msgMapper.insert(msg);
            // 站内信落库后，按配置异步推企微群
            pushService.push(userId, title, content);
        } catch (Exception e) {
            // 消息不是主链路，失败只记日志
            log.warn("站内消息发送失败 userId={} title={}：{}", userId, title, e.getMessage());
        }
    }

    @Override
    public PageResult<SysMsg> page(Long userId, int pageNum, int pageSize, Integer readFlag) {
        LambdaQueryWrapper<SysMsg> wrapper = new LambdaQueryWrapper<SysMsg>()
                .eq(SysMsg::getUserId, userId)
                .orderByDesc(SysMsg::getCreateTime)
                .orderByDesc(SysMsg::getId);
        if (readFlag != null) {
            wrapper.eq(SysMsg::getReadFlag, readFlag);
        }
        Page<SysMsg> page = msgMapper.selectPage(new Page<>(pageNum, Math.min(pageSize, 100)), wrapper);
        return PageResult.of(page.getTotal(), pageNum, pageSize, page.getRecords());
    }

    @Override
    public long unreadCount(Long userId) {
        return msgMapper.selectCount(new LambdaQueryWrapper<SysMsg>()
                .eq(SysMsg::getUserId, userId)
                .eq(SysMsg::getReadFlag, 0));
    }

    @Override
    public void markRead(Long id, Long userId) {
        SysMsg msg = msgMapper.selectById(id);
        // 不是自己的消息按不存在处理，避免探测
        if (msg == null || !userId.equals(msg.getUserId())) {
            return;
        }
        if (msg.getReadFlag() != null && msg.getReadFlag() == 1) {
            return;
        }
        msg.setReadFlag(1);
        msgMapper.updateById(msg);
    }

    @Override
    public int markAllRead(Long userId) {
        return msgMapper.readAll(userId);
    }

    @Override
    public boolean existsToday(String title) {
        if (title == null || title.isBlank()) {
            return false;
        }
        java.time.LocalDateTime from = java.time.LocalDate.now().atStartOfDay();
        Long n = msgMapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.huisong.system.entity.SysMsg>()
                .eq(com.huisong.system.entity.SysMsg::getTitle, title)
                .ge(com.huisong.system.entity.SysMsg::getCreateTime, from));
        return n != null && n > 0;
    }

    private String cut(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}
