-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261005193000__sys_dept_menu_perms.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/
-- ============================================================
-- 迁移脚本 V20261005193000：部门管理菜单与权限标识（P02 补口）
-- 库：yc_suite
-- 说明：P02「组织与用户」新增 部门管理 接口（/api/v1/system/depts/**），
--       其 @PreAuthorize 用 sys:dept:list/add/edit/remove。上一支权限种子
--       （V20261005190000）只覆盖了当时已存在的 41 个权限串，部门管理是本次新代码，
--       故单独补一支，不改已提交的种子（改已应用迁移会变更校验和，得让运维 repair，不划算）。
--       id 段仍归平台域 1xxx：1050 部门管理 + 1051~1053 三个按钮。
-- 回滚：code/sql/rollback/U20261005193000__sys_dept_menu_perms.sql（仅删本迁移写入的行）
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (1050, 1000, '部门管理', 'dept', 'system/dept/index', 'sys:dept:list', 'C', 1, 5),
  (1051, 1050, '部门新增', NULL, NULL, 'sys:dept:add', 'F', 1, 1),
  (1052, 1050, '部门修改', NULL, NULL, 'sys:dept:edit', 'F', 1, 2),
  (1053, 1050, '部门删除', NULL, NULL, 'sys:dept:remove', 'F', 1, 3);
