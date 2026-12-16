-- ============================================================
-- 回滚 U20261217100000：撤销编号唯一约束
-- 对应迁移：sql/migration/V20261217100000__demo_unique_keys.sql
-- 只删索引，不动任何数据行。
-- 注意：迁移中途失败时也用本脚本收尾，删掉可能已加上的一部分索引；
--       若某个索引不存在，DROP INDEX 会报错，逐条执行即可。
-- ============================================================
USE yc_suite;

SET NAMES utf8mb4;

ALTER TABLE yc_fin_voucher_item DROP INDEX uk_voucher_line;
ALTER TABLE yc_crm_opportunity DROP INDEX uk_tenant_opp_no;
ALTER TABLE yc_crm_customer DROP INDEX uk_tenant_customer_no;
