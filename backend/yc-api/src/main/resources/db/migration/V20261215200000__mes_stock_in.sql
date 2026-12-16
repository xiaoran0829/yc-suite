-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215200000__mes_stock_in.sql
-- 回滚：见 code/sql/rollback/R20261215200000__mes_stock_in.rollback.sql
-- ============================================================
-- V20261215200000：工单完工入库（生产 → 库存）
-- 说明：工单报满后可一键入库，记录已入库数量防重复入库。
-- 回滚：ALTER TABLE yc_mes_workorder DROP COLUMN stock_in_qty;
-- ============================================================

SET NAMES utf8mb4;

ALTER TABLE yc_mes_workorder
  ADD COLUMN stock_in_qty DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '已入库数量' AFTER done_qty;
