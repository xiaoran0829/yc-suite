-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216130000__oa_archive.sql
-- ============================================================
-- V20261216130000：档案管理（B3-3）
--
-- 功能：归档立卷、卷内文件、检索、借阅归还、保管期限到期提醒
-- 保管期限：PERM 永久 / D30 30年 / D10 10年
-- 回滚：DROP TABLE yc_archive_borrow; DROP TABLE yc_archive_item; DROP TABLE yc_archive;
--       DELETE FROM yc_sys_menu WHERE id BETWEEN 8260 AND 8266;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_archive (
  id            BIGINT NOT NULL AUTO_INCREMENT,
  archive_no    VARCHAR(64)  NOT NULL COMMENT '档号 2026-WS-0001',
  title         VARCHAR(200) NOT NULL COMMENT '题名',
  category      VARCHAR(32)  NOT NULL DEFAULT 'WS' COMMENT 'WS 文书 / KJ 科技 / CW 财务 / RS 人事 / GC 工程 / QT 其他',
  year          SMALLINT     NOT NULL COMMENT '年度',
  keep_period   VARCHAR(16)  NOT NULL DEFAULT 'D10' COMMENT 'PERM/D30/D10',
  secrecy       VARCHAR(16)  NOT NULL DEFAULT 'PUBLIC' COMMENT 'PUBLIC/INTERNAL/SECRET',
  dept_id       BIGINT       NULL COMMENT '归档部门',
  keeper_id     BIGINT       NULL COMMENT '档案员',
  item_count    INT          NOT NULL DEFAULT 0 COMMENT '卷内件数',
  location      VARCHAR(128) NULL COMMENT '存放位置（库房-柜-层）',
  remark        VARCHAR(500) NULL,
  status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 在库 0 已销毁 2 已移交',
  tenant_id     BIGINT       NOT NULL DEFAULT 0,
  create_by     BIGINT       NULL,
  create_time   DATETIME     NULL,
  update_time   DATETIME     NULL,
  del_flag      TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_archive_no (archive_no),
  KEY idx_year (tenant_id, year),
  KEY idx_category (category)
) COMMENT='档案案卷';

CREATE TABLE IF NOT EXISTS yc_archive_item (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  archive_id  BIGINT NOT NULL,
  item_no     INT NOT NULL DEFAULT 1 COMMENT '件号',
  title       VARCHAR(200) NOT NULL COMMENT '文件题名',
  doc_date    DATE NULL COMMENT '文件日期',
  page_count  INT NULL COMMENT '页数',
  attach_url  VARCHAR(500) NULL,
  PRIMARY KEY (id),
  KEY idx_archive (archive_id)
) COMMENT='卷内文件';

CREATE TABLE IF NOT EXISTS yc_archive_borrow (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  archive_id   BIGINT NOT NULL,
  borrower_id  BIGINT NOT NULL,
  borrow_date  DATE NOT NULL,
  due_date     DATE NULL COMMENT '应归还日期',
  return_date  DATE NULL COMMENT '实际归还',
  reason       VARCHAR(255) NULL COMMENT '借阅事由',
  approver_id  BIGINT NULL,
  status       TINYINT NOT NULL DEFAULT 0 COMMENT '0 借出 1 已归还 2 逾期',
  tenant_id    BIGINT NOT NULL DEFAULT 0,
  create_time  DATETIME NULL,
  PRIMARY KEY (id),
  KEY idx_archive (archive_id),
  KEY idx_borrower (borrower_id)
) COMMENT='档案借阅';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8260, 2000, '档案管理', 'archive', 'oa/ArchiveList', 'oa:arc:list',   'C', 1, 8),
  (8261, 8260, '归档',     '',        NULL,             'oa:arc:add',    'F', 1, 1),
  (8262, 8260, '编辑',     '',        NULL,             'oa:arc:edit',   'F', 1, 2),
  (8263, 8260, '借阅',     '',        NULL,             'oa:arc:borrow', 'F', 1, 3),
  (8264, 8260, '归还',     '',        NULL,             'oa:arc:return', 'F', 1, 4),
  (8265, 8260, '销毁',     '',        NULL,             'oa:arc:destroy','F', 1, 5);
