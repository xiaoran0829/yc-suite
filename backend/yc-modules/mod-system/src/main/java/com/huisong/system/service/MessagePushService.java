package com.huisong.system.service;

/**
 * 外部消息推送（站内信之外的渠道）。
 *
 * @author 技术线
 * @since 2026-12-15
 */
public interface MessagePushService {

    /** 推送一条消息到已启用的外部渠道（企微群机器人）。失败只记日志，不抛异常。 */
    void push(Long userId, String title, String content);

    /** 试推一条测试消息，返回结果描述（管理员在系统设置里点「测试」用） */
    String test(String webhook);

    /** 发送一条纯文本到指定 webhook（供测试复用） */
    boolean sendWecomText(String webhook, String content);
}
