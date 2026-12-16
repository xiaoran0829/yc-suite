-- ============================================================
-- 回滚 U20261217130000：撤销菜单组件对齐
-- 恢复原 component 与 visible 值（原值来自迁移前的线上库导出）
-- ============================================================
USE yc_suite;

SET NAMES utf8mb4;

UPDATE yc_sys_menu SET component = 'system/dept/index' WHERE id = 1050;
UPDATE yc_sys_menu SET component = 'wf/TodoList'       WHERE id = 3100;
UPDATE yc_sys_menu SET component = 'wf/def/index'      WHERE id = 3400;

UPDATE yc_sys_menu SET visible = 1
 WHERE id IN (2300, 8003, 8004, 8005, 8006, 8007, 8008, 8010);

UPDATE yc_sys_menu SET path = 'def'    WHERE id = 3400;
UPDATE yc_sys_menu SET path = 'report' WHERE id = 8009;
UPDATE yc_sys_menu SET path = 'form'   WHERE id = 8270;
UPDATE yc_sys_menu SET sort = 8        WHERE id = 8000;
