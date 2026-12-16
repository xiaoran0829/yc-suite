package com.huisong.system.listener;

import com.huisong.framework.event.MessageNotify;
import com.huisong.system.entity.SysUser;
import com.huisong.system.mapper.SysUserMapper;
import com.huisong.system.notify.WeComNotifier;
import com.huisong.system.service.MessageService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 站内消息事件监听：落 yc_msg，再尝试企微推送。
 *
 * <p>顺序很重要：<b>先落库，再推通道</b>。通道失败不影响站内信，
 * 站内信失败也不影响业务（MessageService 内部已吞异常）。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Component
public class MessageNotifyListener {

    private final MessageService messageService;
    private final SysUserMapper userMapper;
    private final WeComNotifier weComNotifier;

    public MessageNotifyListener(MessageService messageService, SysUserMapper userMapper,
                                 WeComNotifier weComNotifier) {
        this.messageService = messageService;
        this.userMapper = userMapper;
        this.weComNotifier = weComNotifier;
    }

    @EventListener
    public void onMessage(MessageNotify event) {
        // 1) 站内信（一定落库）
        messageService.send(event.userId(), event.title(), event.content(),
                event.bizType(), event.bizId(), event.link());

        // 2) 企微（未配置或用户没绑 UserID 就跳过）
        if (!weComNotifier.enabled() || event.userId() == null) {
            return;
        }
        try {
            SysUser user = userMapper.selectById(event.userId());
            if (user == null || !StringUtils.hasText(user.getWecomUserId())) {
                return;
            }
            String desc = event.content() == null ? event.title() : event.content();
            String url = StringUtils.hasText(event.link())
                    ? "http://localhost:8080" + event.link() : null;
            weComNotifier.sendCard(user.getWecomUserId(), event.title(), desc, url);
        } catch (Exception ignored) {
            // 通道异常不影响主链路
        }
    }
}
