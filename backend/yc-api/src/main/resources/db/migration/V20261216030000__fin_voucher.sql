-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216030000__fin_voucher.sql
-- ============================================================
-- V20261216030000：凭证与分录（会计引擎 Y2）
-- 依据：13_YC系统迭代/30_YC会计引擎设计.md 第三节
-- 回滚：DROP TABLE yc_fin_voucher_item; DROP TABLE yc_fin_voucher; DROP TABLE yc_fin_period;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_fin_voucher (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  voucher_no   VARCHAR(32)  NOT NULL COMMENT '凭证号 记-2026-12-0001',
  period       VARCHAR(7)   NOT NULL COMMENT '会计期间 2026-12',
  voucher_date DATE         NOT NULL,
  voucher_type VARCHAR(16)  NOT NULL DEFAULT 'JZ' COMMENT 'JZ 记账 / XJ 现金 / YH 银行',
  source       VARCHAR(16)  NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL 手工 / AUTO 自动',
  biz_type     VARCHAR(32)  NULL COMMENT 'EXPENSE/PURCHASE_IN/SALES_OUT/RECEIPT/PAYMENT/SALARY',
  biz_id       BIGINT       NULL COMMENT '来源单据 id',
  biz_no       VARCHAR(64)  NULL COMMENT '来源单号',
  summary      VARCHAR(500) NULL COMMENT '凭证摘要',
  total_debit  DECIMAL(18,2) NOT NULL DEFAULT 0,
  total_credit DECIMAL(18,2) NOT NULL DEFAULT 0,
  attach_count INT          NOT NULL DEFAULT 0,
  status       TINYINT      NOT NULL DEFAULT 0 COMMENT '0草稿 1已审核 2已记账 3已作废',
  audit_by     BIGINT       NULL,
  audit_time   DATETIME     NULL,
  post_by      BIGINT       NULL,
  post_time    DATETIME     NULL,
  created_by   BIGINT       NULL,
  create_time  DATETIME     NULL,
  tenant_id    BIGINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_voucher_no (voucher_no),
  KEY idx_period (tenant_id, period),
  KEY idx_biz (biz_type, biz_id)
) COMMENT='会计凭证';

CREATE TABLE IF NOT EXISTS yc_fin_voucher_item (
  id            BIGINT NOT NULL AUTO_INCREMENT,
  voucher_id    BIGINT      NOT NULL,
  line_no       INT         NOT NULL COMMENT '行号',
  summary       VARCHAR(255) NULL COMMENT '分录摘要',
  subject_code  VARCHAR(32) NOT NULL COMMENT '科目编码',
  subject_name  VARCHAR(100) NULL COMMENT '科目名称（冗余，便于查询）',
  direction     VARCHAR(8)  NOT NULL COMMENT 'D 借 / C 贷',
  amount        DECIMAL(18,2) NOT NULL,
  aux_dept_id   BIGINT      NULL COMMENT '辅助核算：部门',
  aux_customer_id BIGINT    NULL COMMENT '辅助核算：客户',
  aux_supplier_id BIGINT    NULL COMMENT '辅助核算：供应商',
  PRIMARY KEY (id),
  KEY idx_voucher (voucher_id),
  KEY idx_subject (subject_code)
) COMMENT='凭证分录';

CREATE TABLE IF NOT EXISTS yc_fin_period (
  id         BIGINT NOT NULL AUTO_INCREMENT,
  period     VARCHAR(7) NOT NULL COMMENT '2026-12',
  status     TINYINT    NOT NULL DEFAULT 0 COMMENT '0开放 1已结转 2已结账',
  close_by   BIGINT     NULL,
  close_time DATETIME   NULL,
  tenant_id  BIGINT     NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_period (tenant_id, period)
) COMMENT='会计期间';
