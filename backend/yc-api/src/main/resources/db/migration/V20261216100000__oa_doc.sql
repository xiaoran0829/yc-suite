-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216100000__oa_doc.sql
-- ============================================================
-- V20261216100000：公文管理（B2 政企刚需之四 · 简化版）
--
-- 说明：先做「文种 + 流程 + 归档」，不做国标红头版式（后续可加模板渲染）。
-- 流程：拟稿 → 核稿 → 签发 → 分发 → 归档；退回可回拟稿。
-- 回滚：DROP TABLE yc_doc; DELETE FROM yc_sys_menu WHERE id BETWEEN 8230 AND 8236;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_doc (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  doc_no       VARCHAR(64)  NOT NULL COMMENT '发文字号 慧淞〔2026〕1号',
  doc_type     VARCHAR(16)  NOT NULL COMMENT '通知/请示/报告/批复/函/纪要/决定/意见',
  title        VARCHAR(200) NOT NULL COMMENT '标题',
  secrecy      VARCHAR(16)  NOT NULL DEFAULT 'PUBLIC' COMMENT 'PUBLIC 公开 / INTERNAL 内部 / SECRET 秘密',
  urgency      VARCHAR(16)  NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL 普通 / URGENT 急件 / FLASH 特急',
  drafter_id   BIGINT       NOT NULL COMMENT '拟稿人',
  dept_id      BIGINT       NULL COMMENT '主办部门',
  main_to      VARCHAR(500) NULL COMMENT '主送单位',
  copy_to      VARCHAR(500) NULL COMMENT '抄送单位',
  content      LONGTEXT     NULL COMMENT '正文',
  attach_url   VARCHAR(500) NULL COMMENT '附件',
  status       TINYINT      NOT NULL DEFAULT 0 COMMENT '0拟稿 1核稿 2待签发 3已签发 4已分发 5已归档 6已退回',
  checker_id   BIGINT       NULL COMMENT '核稿人',
  signer_id    BIGINT       NULL COMMENT '签发人',
  check_time   DATETIME     NULL,
  sign_time    DATETIME     NULL,
  issue_time   DATETIME     NULL,
  archive_date DATE         NULL COMMENT '归档日期',
  back_reason  VARCHAR(500) NULL COMMENT '退回原因',
  tenant_id    BIGINT       NOT NULL DEFAULT 0,
  create_time  DATETIME     NULL,
  update_time  DATETIME     NULL,
  del_flag     TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_doc_no (doc_no),
  KEY idx_status (tenant_id, status),
  KEY idx_drafter (drafter_id),
  KEY idx_type (doc_type)
) COMMENT='公文';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8230, 2000, '公文管理', 'doc',      'oa/DocList', 'oa:doc:list',  'C', 1, 2),
  (8231, 8230, '拟稿',     '',         NULL,         'oa:doc:add',   'F', 1, 1),
  (8232, 8230, '核稿',     '',         NULL,         'oa:doc:check', 'F', 1, 2),
  (8233, 8230, '签发',     '',         NULL,         'oa:doc:sign',  'F', 1, 3),
  (8234, 8230, '分发',     '',         NULL,         'oa:doc:issue', 'F', 1, 4),
  (8235, 8230, '归档',     '',         NULL,         'oa:doc:archive','F',1, 5),
  (8236, 8230, '退回',     '',         NULL,         'oa:doc:back',  'F', 1, 6);
