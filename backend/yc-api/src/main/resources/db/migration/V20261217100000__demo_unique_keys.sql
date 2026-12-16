-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261217100000__demo_unique_keys.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/
-- ============================================================
-- V20261217100000：编号唯一约束加固（幂等前提）
--
-- 背景：crm_customer.customer_no、crm_opportunity.opp_no 只有普通索引，
--       演示脚本无法用 ON DUPLICATE KEY UPDATE 做幂等，只能「按编号删除再插入」，
--       而删除重插会改变主键 id，导致合同/商机里的 customer_id 断链。
--       凭证明细也没有 (voucher_id, line_no) 唯一键，重跑只能整表删明细再重建，
--       明细 id 每次都变，将来审计/附件引用明细 id 会断。
--
-- 设计口径（重要，别再改成全局唯一）：
--   * 业务编号按租户隔离：UNIQUE(tenant_id, customer_no) 而不是 UNIQUE(customer_no)，
--     否则多租户时不同租户的同号客户会冲突。
--   * 演示数据用不可碰撞的编号段（KH2026xxx / SJ2026xxx），不依赖全局唯一。
--   * 软删行仍占用编号 —— 这是明确选择：编号永久不可复用，
--     UPSERT 命中软删行时按「恢复」处理（脚本里显式 del_flag=0）。
--
-- 前置检查（必须先在目标库执行，结果为 0 行才能继续）：
--   SELECT tenant_id, customer_no, COUNT(*) c FROM yc_crm_customer
--    WHERE customer_no IS NOT NULL GROUP BY tenant_id, customer_no HAVING c > 1;
--   SELECT tenant_id, opp_no, COUNT(*) c FROM yc_crm_opportunity
--    WHERE opp_no IS NOT NULL GROUP BY tenant_id, opp_no HAVING c > 1;
--   SELECT voucher_id, line_no, COUNT(*) c FROM yc_fin_voucher_item
--    GROUP BY voucher_id, line_no HAVING c > 1;
--   如有重复，须先人工去重，本脚本不会自动删数据。
--
-- 失败行为：任何一条 ALTER 失败，本迁移整体失败。
--   注意 MySQL 的 ALTER 是隐式提交的 DDL，**不由事务回滚**；
--   若执行到第二条失败，需按 rollback 脚本把已加上的索引手动删掉再重试。
--   （旧版本注释写过"不会留下半成品"，那是错的，此处更正。）
-- 回滚：sql/rollback/U20261217100000__demo_unique_keys.rollback.sql
-- ============================================================

SET NAMES utf8mb4;

-- 客户编号：按租户唯一
ALTER TABLE yc_crm_customer
  ADD UNIQUE KEY uk_tenant_customer_no (tenant_id, customer_no);

-- 商机编号：按租户唯一
ALTER TABLE yc_crm_opportunity
  ADD UNIQUE KEY uk_tenant_opp_no (tenant_id, opp_no);

-- 凭证明细行号唯一：让明细可以按 (voucher_id, line_no) UPSERT，
-- 重跑不再整段删明细、明细 id 保持稳定。
ALTER TABLE yc_fin_voucher_item
  ADD UNIQUE KEY uk_voucher_line (voucher_id, line_no);
