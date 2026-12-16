-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216040000__fin_perm.sql
-- ============================================================
-- V20261216040000：财务菜单授权给超级管理员
-- 说明：admin 角色（id=1）需要 8000–8028 全部财务菜单与权限点
-- 回滚：DELETE FROM yc_sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 8000 AND 8099;
-- ============================================================

SET NAMES utf8mb4;

INSERT IGNORE INTO yc_sys_role_menu (role_id, menu_id)
SELECT 1, id FROM yc_sys_menu WHERE id BETWEEN 8000 AND 8028;
