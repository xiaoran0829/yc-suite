-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215190000__erp_report.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/R20261215190000__erp_report.rollback.sql
-- ============================================================
-- V20261215190000：进销存报表权限与菜单
-- 回滚：DELETE FROM yc_sys_menu WHERE id = 7111;
-- ============================================================

SET NAMES utf8mb4;

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (7111, 7000, '经营报表', 'report', 'erp/ReportList', 'erp:report:view', 'C', 1, 4);
