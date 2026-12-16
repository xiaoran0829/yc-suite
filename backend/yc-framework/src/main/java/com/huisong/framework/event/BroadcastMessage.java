package com.huisong.framework.event;

/**
 * 广播类消息：给「管理员组」全体发一条，而不是指定某个人。
 *
 * <p>用于定时任务的结果通报（库存预警、合同到期汇总）——
 * 逐个指定 userId 会让任务代码耦合用户模型，故用广播 + 监听端解析收件人。</p>
 *
 * @param title   标题
 * @param content 正文
 * @param bizType 业务类型
 * @param link    站内跳转路径
 * @author 技术线
 * @since 2026-12-10
 */
public record BroadcastMessage(String title, String content, String bizType, String link) {
}
