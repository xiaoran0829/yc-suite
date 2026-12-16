-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215210000__mes_stockin_perm.sql
-- ============================================================
-- V20261215210000：工单入库权限点
-- 回滚：DELETE FROM yc_sys_menu WHERE id = 6105;
-- ============================================================

SET NAMES utf8mb4;

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (6105, 6100, '工单入库', '', NULL, 'mes:order:stockin', 'F', 1, 5);
