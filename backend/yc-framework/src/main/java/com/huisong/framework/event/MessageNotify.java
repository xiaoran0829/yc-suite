package com.huisong.framework.event;

/**
 * 站内消息通知事件（发布方只管发，落库由 mod-system 的消息模块负责）。
 *
 * <p>用事件而不是直接依赖：mod-workflow / mod-contract 不需要依赖 mod-system，
 * 消息模块换实现（站内信 → 企微 → 邮件）时业务侧零改动。</p>
 *
 * @param userId  接收人
 * @param title   标题
 * @param content 正文（可为空）
 * @param bizType 业务类型（wf_task / contract / oa_apply）
 * @param bizId   业务ID
 * @param link    站内跳转路径
 * @author 技术线
 * @since 2026-12-10
 */
public record MessageNotify(Long userId, String title, String content,
                            String bizType, Long bizId, String link) {
}
