-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261006130000__sys_menu_align.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/
-- ============================================================
-- 迁移脚本 V20261006130000：菜单/权限与实际功能对齐
-- 库：yc_suite
-- 背景：菜单树里的「组件路径」与前端实际页面文件名对不上；且缺「部门管理」菜单。
--       同时把「有菜单、没页面/没接口」的项显式收敛，避免管理员看到点了没反应的入口。
-- 变更：
--   1) 新增「部门管理」菜单（C）+ 增/改/删按钮（F），perms 与后端 @PreAuthorize 对齐。
--   2) 对齐各 C 类菜单的 component 到前端实际文件（如 system/UserList）。
--   3) 尚无页面/接口的菜单置 visible=0（预留，待 UI 补齐后置回 1）：
--      字典管理、参数设置、我的已办、流程实例、跟进记录。
-- 范围：只写系统菜单/权限数据，不动业务表。
-- 回滚：见文件头回滚块 / code/sql/rollback/U20261006130000__sys_menu_align.sql
-- ============================================================

SET NAMES utf8mb4;

-- ---------- 1) 新增「部门管理」菜单 ----------
INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (1700, 1000, '部门管理', 'dept', 'system/DeptList', 'sys:dept:list', 'C', 1, 35),
  (1701, 1700, '部门新增', NULL, NULL, 'sys:dept:add', 'F', 1, 1),
  (1702, 1700, '部门修改', NULL, NULL, 'sys:dept:edit', 'F', 1, 2),
  (1703, 1700, '部门删除', NULL, NULL, 'sys:dept:remove', 'F', 1, 3);

-- ---------- 2) 组件路径对齐前端实际页面 ----------
UPDATE yc_sys_menu SET component = 'system/UserList'     WHERE id = 1100;
UPDATE yc_sys_menu SET component = 'system/RoleList'     WHERE id = 1200;
UPDATE yc_sys_menu SET component = 'system/MenuList'     WHERE id = 1300;
UPDATE yc_sys_menu SET component = 'system/LogList'      WHERE id = 1600;
UPDATE yc_sys_menu SET component = 'oa/NoticeList'       WHERE id = 2100;
UPDATE yc_sys_menu SET component = 'oa/ApplyList'        WHERE id = 2200;
UPDATE yc_sys_menu SET component = 'wf/TodoList'         WHERE id = 3100;
UPDATE yc_sys_menu SET component = 'crm/CustomerList'    WHERE id = 4100;
UPDATE yc_sys_menu SET component = 'crm/OpportunityList' WHERE id = 4200;
UPDATE yc_sys_menu SET component = 'contract/ContractList' WHERE id = 5100;

-- ---------- 3) 暂无页面/接口的菜单先隐藏（预留） ----------
UPDATE yc_sys_menu SET visible = 0 WHERE id IN (1400, 1500, 3200, 3300, 4300);
