-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216120000__oa_supervise.sql
-- ============================================================
-- V20261216120000：督查督办（B3-2）
--
-- 功能：督办立项（来源：会议决议/领导批示/公文/检查）、责任分解、进度更新、催办、办结、超期判定
-- 回滚：DROP TABLE yc_supervise_log; DROP TABLE yc_supervise;
--       DELETE FROM yc_sys_menu WHERE id BETWEEN 8250 AND 8256;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_supervise (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  sp_no        VARCHAR(32)  NOT NULL COMMENT '督办编号 DB202612-0001',
  title        VARCHAR(200) NOT NULL COMMENT '督办事项',
  source       VARCHAR(32)  NOT NULL DEFAULT 'MEETING' COMMENT 'MEETING 会议 / LEADER 领导批示 / DOC 公文 / CHECK 检查 / OTHER',
  source_ref   VARCHAR(128) NULL COMMENT '来源单号或会议号',
  content      TEXT         NULL COMMENT '事项说明与要求',
  dept_id      BIGINT       NULL COMMENT '责任部门',
  owner_id     BIGINT       NOT NULL COMMENT '责任人',
  issuer_id    BIGINT       NOT NULL COMMENT '交办人',
  start_date   DATE         NULL,
  due_date     DATE         NOT NULL COMMENT '要求完成时间',
  finish_date  DATE         NULL COMMENT '实际完成',
  priority     VARCHAR(16)  NOT NULL DEFAULT 'NORMAL' COMMENT 'HIGH 重点 / NORMAL 一般',
  progress     INT          NOT NULL DEFAULT 0 COMMENT '进度 0-100',
  status       TINYINT      NOT NULL DEFAULT 0 COMMENT '0 待办 1 进行中 2 已办结 3 已超期 4 已取消',
  urge_count   INT          NOT NULL DEFAULT 0 COMMENT '催办次数',
  last_urge_at DATETIME     NULL,
  result       VARCHAR(1000) NULL COMMENT '办理结果',
  tenant_id    BIGINT       NOT NULL DEFAULT 0,
  create_by    BIGINT       NULL,
  create_time  DATETIME     NULL,
  update_time  DATETIME     NULL,
  del_flag     TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_sp_no (sp_no),
  KEY idx_owner (owner_id, status),
  KEY idx_due (tenant_id, due_date)
) COMMENT='督查督办';

CREATE TABLE IF NOT EXISTS yc_supervise_log (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  sp_id       BIGINT NOT NULL,
  action      VARCHAR(16) NOT NULL COMMENT 'CREATE/PROGRESS/URGE/FINISH/CANCEL',
  content     VARCHAR(1000) NULL,
  operator_id BIGINT NULL,
  create_time DATETIME NULL,
  PRIMARY KEY (id),
  KEY idx_sp (sp_id)
) COMMENT='督办流转记录';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8250, 2000, '督查督办', 'supervise', 'oa/SuperviseList', 'oa:sp:list',   'C', 1, 7),
  (8251, 8250, '立项',     '',          NULL,               'oa:sp:add',    'F', 1, 1),
  (8252, 8250, '更新进度', '',          NULL,               'oa:sp:progress','F',1, 2),
  (8253, 8250, '催办',     '',          NULL,               'oa:sp:urge',   'F', 1, 3),
  (8254, 8250, '办结',     '',          NULL,               'oa:sp:finish', 'F', 1, 4),
  (8255, 8250, '取消',     '',          NULL,               'oa:sp:cancel', 'F', 1, 5);
