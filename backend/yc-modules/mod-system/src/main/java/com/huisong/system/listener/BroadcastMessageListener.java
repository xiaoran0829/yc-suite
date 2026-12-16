package com.huisong.system.listener;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.framework.event.BroadcastMessage;
import com.huisong.system.entity.SysRole;
import com.huisong.system.entity.SysUser;
import com.huisong.system.entity.SysUserRole;
import com.huisong.system.mapper.SysRoleMapper;
import com.huisong.system.mapper.SysUserMapper;
import com.huisong.system.mapper.SysUserRoleMapper;
import com.huisong.system.service.MessageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 广播消息监听：把 BroadcastMessage 分发给「超级管理员」角色的所有在用账号。
 *
 * <p>为什么发给 admin 组而不是所有人：库存预警、合同到期这类是需要有人负责的事，
 * 发给 50 个人等于没人管。V1.3 做「订阅式通知」时再让人自己选。</p>
 *
 * @author 技术线
 * @since 2026-12-10
 */
@Component
public class BroadcastMessageListener {

    private static final Logger log = LoggerFactory.getLogger(BroadcastMessageListener.class);

    private final MessageService messageService;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysUserMapper userMapper;

    public BroadcastMessageListener(MessageService messageService, SysRoleMapper roleMapper,
                                    SysUserRoleMapper userRoleMapper, SysUserMapper userMapper) {
        this.messageService = messageService;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.userMapper = userMapper;
    }

    @EventListener
    public void onBroadcast(BroadcastMessage event) {
        try {
            // 幂等：同标题当天只发一次（定时任务被手工重复触发时不刷屏）
            if (messageService.existsToday(event.title())) {
                log.info("广播消息今日已发送，跳过 标题={}", event.title());
                return;
            }
            List<Long> userIds = adminUserIds();
            for (Long uid : userIds) {
                messageService.send(uid, event.title(), event.content(),
                        event.bizType(), null, event.link());
            }
            log.info("广播消息已分发 标题={} 收件人={}", event.title(), userIds.size());
        } catch (Exception e) {
            log.warn("广播消息分发失败：{}", e.getMessage());
        }
    }

    /** admin 角色下的在用用户 id */
    private List<Long> adminUserIds() {
        SysRole role = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleKey, "admin").last("limit 1"));
        if (role == null) {
            return List.of();
        }
        List<Long> ids = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                        .eq(SysUserRole::getRoleId, role.getId()))
                .stream().map(SysUserRole::getUserId).collect(Collectors.toList());
        if (ids.isEmpty()) {
            return List.of();
        }
        return userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .in(SysUser::getId, ids)
                        .eq(SysUser::getStatus, 1))
                .stream().map(SysUser::getId).collect(Collectors.toList());
    }
}
