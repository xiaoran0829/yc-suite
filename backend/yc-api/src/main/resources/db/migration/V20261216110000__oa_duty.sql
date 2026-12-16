-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216110000__oa_duty.sql
-- ============================================================
-- V20261216110000：值班管理（B3-1）
--
-- 功能：排班（日期+班次+值班人）、我的值班、值班日志、交接班
-- 班次：DAY 白班 / NIGHT 夜班 / FULL 全天
-- 回滚：DROP TABLE yc_duty_log; DROP TABLE yc_duty;
--       DELETE FROM yc_sys_menu WHERE id BETWEEN 8240 AND 8245;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_duty (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  duty_date   DATE         NOT NULL COMMENT '值班日期',
  shift       VARCHAR(16)  NOT NULL DEFAULT 'DAY' COMMENT 'DAY 白班 / NIGHT 夜班 / FULL 全天',
  user_id     BIGINT       NOT NULL COMMENT '值班人',
  leader_id   BIGINT       NULL COMMENT '带班领导',
  phone       VARCHAR(32)  NULL COMMENT '值班电话',
  dept_id     BIGINT       NULL,
  status      TINYINT      NOT NULL DEFAULT 0 COMMENT '0 待值班 1 值班中 2 已完成 3 已换班',
  handover    VARCHAR(1000) NULL COMMENT '交接班说明',
  tenant_id   BIGINT       NOT NULL DEFAULT 0,
  create_by   BIGINT       NULL,
  create_time DATETIME     NULL,
  update_time DATETIME     NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_duty (tenant_id, duty_date, shift, user_id),
  KEY idx_date (tenant_id, duty_date),
  KEY idx_user (user_id)
) COMMENT='值班安排';

CREATE TABLE IF NOT EXISTS yc_duty_log (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  duty_id     BIGINT       NULL COMMENT '关联值班安排',
  log_date    DATE         NOT NULL,
  log_time    DATETIME     NOT NULL,
  log_type    VARCHAR(32)  NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL 常规 / EVENT 事件 / HANDOVER 交接 / PATROL 巡查',
  content     VARCHAR(2000) NOT NULL COMMENT '记录内容',
  handler_id  BIGINT       NULL COMMENT '处理人',
  result      VARCHAR(500) NULL COMMENT '处理结果',
  tenant_id   BIGINT       NOT NULL DEFAULT 0,
  create_time DATETIME     NULL,
  PRIMARY KEY (id),
  KEY idx_duty (duty_id),
  KEY idx_date (tenant_id, log_date)
) COMMENT='值班日志';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8240, 2000, '值班管理', 'duty', 'oa/DutyList', 'oa:duty:list',  'C', 1, 6),
  (8241, 8240, '排班',     '',     NULL,          'oa:duty:add',   'F', 1, 1),
  (8242, 8240, '换班',     '',     NULL,          'oa:duty:swap',  'F', 1, 2),
  (8243, 8240, '值班日志', '',     NULL,          'oa:duty:log',   'F', 1, 3),
  (8244, 8240, '交接班',   '',     NULL,          'oa:duty:handover', 'F', 1, 4);
