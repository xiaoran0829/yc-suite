-- ============================================================
-- 回滚 U20261006130000：撤销「菜单/权限与实际功能对齐」
-- 1) 删除本迁移新增的部门管理菜单（含按钮）
-- 2) component 还原为迁移前的值
-- 3) visible 还原为 1
-- ============================================================
SET NAMES utf8mb4;

DELETE FROM yc_sys_menu WHERE id IN (1700, 1701, 1702, 1703);

UPDATE yc_sys_menu SET component = 'system/user/index'     WHERE id = 1100;
UPDATE yc_sys_menu SET component = 'system/role/index'     WHERE id = 1200;
UPDATE yc_sys_menu SET component = 'system/menu/index'     WHERE id = 1300;
UPDATE yc_sys_menu SET component = 'system/log/index'      WHERE id = 1600;
UPDATE yc_sys_menu SET component = 'oa/notice/index'       WHERE id = 2100;
UPDATE yc_sys_menu SET component = 'oa/apply/index'        WHERE id = 2200;
UPDATE yc_sys_menu SET component = 'wf/todo/index'         WHERE id = 3100;
UPDATE yc_sys_menu SET component = 'crm/customer/index'    WHERE id = 4100;
UPDATE yc_sys_menu SET component = 'crm/opportunity/index' WHERE id = 4200;
UPDATE yc_sys_menu SET component = 'contract/index'        WHERE id = 5100;

UPDATE yc_sys_menu SET visible = 1 WHERE id IN (1400, 1500, 3200, 3300, 4300);
