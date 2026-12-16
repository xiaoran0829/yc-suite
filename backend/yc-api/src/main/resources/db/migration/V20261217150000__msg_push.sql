-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261217150000__msg_push.sql
-- ============================================================
-- V20261217150000：消息推送配置（企微 webhook）
--
-- 配置项：
--   msg.push.enabled          是否启用（true/false）
--   msg.push.wecom.webhook    企业微信群机器人 webhook 地址
-- 回滚：DELETE FROM yc_sys_config WHERE config_key LIKE 'msg.push.%';
-- ============================================================
SET NAMES utf8mb4;

INSERT IGNORE INTO yc_sys_config (config_key, config_value, config_group, is_public, sort, remark) VALUES
('msg.push.enabled', 'false', 'push', 0, 100, '站内信之外推送到企业微信群（true/false）'),
('msg.push.wecom.webhook', '', 'push', 0, 101, '群机器人地址：https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=xxx');
