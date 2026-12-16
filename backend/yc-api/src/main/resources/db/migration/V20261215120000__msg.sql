-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215120000__msg.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/R20261215120000__msg.rollback.sql
-- ============================================================
-- V20261215120000：站内消息（消息中心第一批）
-- 背景：审批到达/结果完全没有通知，系统只能靠人主动登录看。
--       本表是消息中心的落库层，企微/邮件通道后续接（同一张表 + 通道状态）。
-- 回滚：DROP TABLE IF EXISTS yc_msg;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_msg (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  user_id     BIGINT       NOT NULL COMMENT '接收人',
  title       VARCHAR(200) NOT NULL,
  content     VARCHAR(1000) NULL,
  biz_type    VARCHAR(32)  NULL COMMENT '业务类型：wf_task / contract / oa_apply',
  biz_id      BIGINT       NULL COMMENT '业务ID，用于跳转与去重',
  link        VARCHAR(255) NULL COMMENT '站内跳转路径',
  read_flag   TINYINT      NOT NULL DEFAULT 0 COMMENT '0未读 1已读',
  create_time DATETIME     NULL,
  PRIMARY KEY (id),
  KEY idx_user_read (user_id, read_flag, create_time),
  KEY idx_biz (biz_type, biz_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内消息';
