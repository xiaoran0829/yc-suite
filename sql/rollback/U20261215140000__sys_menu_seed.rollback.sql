-- ============================================================
-- 回滚 U20261215140000：撤销菜单种子
-- 对应迁移：sql/migration/V20261215140000__sys_menu_seed.sql
-- 范围：仅 1000–7199 段（本迁移写入的菜单），不动 8000+ 财务菜单。
-- 说明：yc_sys_role_menu 引用了这些 menu_id，必须先清授权再删菜单，
--       否则会留下指向不存在菜单的孤儿授权行。
-- 前置：回滚须按 Flyway 逆序执行，执行到本脚本时后续迁移已先回滚。
-- ============================================================
USE yc_suite;

SET NAMES utf8mb4;

-- 1) 先清掉指向种子菜单的角色授权
DELETE FROM yc_sys_role_menu WHERE menu_id BETWEEN 1000 AND 7199;

-- 2) 再删菜单本体（自底向上，先子后父）
DELETE FROM yc_sys_menu WHERE parent_id BETWEEN 1000 AND 7199;
DELETE FROM yc_sys_menu WHERE id BETWEEN 1000 AND 7199;
