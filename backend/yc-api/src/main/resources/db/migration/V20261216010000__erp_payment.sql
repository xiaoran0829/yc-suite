-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216010000__erp_payment.sql
-- 回滚：见 code/sql/rollback/R20261216010000__erp_payment.rollback.sql
-- ============================================================
-- V20261216010000：收付款登记（应收应付的「实」）
--
-- 背景：应收应付报表只能看到「应」多少，看不到「实收/实付」多少。
-- 本表记录实际收付款，报表用它算出「实收余额」。
--
-- 口径：
--   应收（业务）= 单据总额 − 已发货金额   ← 还没交货的不算应收
--   已收款（财务）= 本表按客户汇总的收款金额
--   实收余额 = 应收 − 已收款
--
-- 回滚：DROP TABLE yc_erp_payment;
--       DELETE FROM yc_sys_menu WHERE id IN (7116,7117);
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_erp_payment (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  pay_no      VARCHAR(64)   NOT NULL COMMENT '收付款单号',
  pay_type    VARCHAR(16)   NOT NULL COMMENT 'RECEIVE 收款 / PAY 付款',
  party_id    BIGINT        NOT NULL COMMENT '往来单位（客户或供应商）',
  amount      DECIMAL(18,2) NOT NULL COMMENT '金额',
  pay_date    DATE          NOT NULL COMMENT '收付款日期',
  method      VARCHAR(32)   NULL COMMENT '方式：银行转账/现金/承兑/其他',
  reference   VARCHAR(128)  NULL COMMENT '流水号/凭证号',
  remark      VARCHAR(500)  NULL,
  tenant_id   BIGINT        NOT NULL DEFAULT 0,
  create_by   BIGINT        NULL,
  create_time DATETIME      NULL,
  del_flag    TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_pay_no (pay_no),
  KEY idx_party (party_id, pay_type),
  KEY idx_date (pay_date)
) COMMENT='收付款登记';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (7116, 7111, '收款登记', '', NULL, 'erp:payment:receive', 'F', 1, 1),
  (7117, 7111, '付款登记', '', NULL, 'erp:payment:pay',     'F', 1, 2);
