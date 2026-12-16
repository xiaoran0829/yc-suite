-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215170000__erp_stock_out.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/R20261215170000__erp_stock_out.rollback.sql
-- ============================================================
-- V20261215170000：出库权限点
-- 回滚：DELETE FROM yc_sys_menu WHERE id = 7106;
-- ============================================================

SET NAMES utf8mb4;

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (7106, 7104, '手工出库', '', NULL, 'erp:stock:out', 'F', 1, 2);
