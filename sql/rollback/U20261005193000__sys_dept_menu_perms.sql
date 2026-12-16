-- ============================================================
-- 回滚脚本 U20261005193000：撤销 部门管理菜单与权限标识
-- 库：yc_suite
-- 执行前先看：SELECT id, menu_name, perms FROM yc_sys_menu WHERE id BETWEEN 1050 AND 1053;
-- 顺序：先断角色授权（role_menu），再删菜单，避免脏授权
-- ============================================================
USE yc_suite;

SET NAMES utf8mb4;

DELETE FROM yc_sys_role_menu WHERE menu_id BETWEEN 1050 AND 1053;
DELETE FROM yc_sys_menu WHERE id BETWEEN 1050 AND 1053;
