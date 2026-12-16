-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261015093000__wf_def_menu_perms.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/
-- ============================================================
-- 迁移脚本 V20261015093000：流程定义管理菜单与权限（INSERT-only）
-- 库：由执行侧显式指定（演练 = yc_suite_test；生产 = yc_suite）——本脚本**不含 USE**
-- 背景：P1 流程设计器需要「流程定义」入口；后端 WfDefController 已按
--       wf:def:view / wf:def:edit / wf:def:publish 三个权限串加 @PreAuthorize，
--       本迁移把对应菜单/按钮权限落进 yc_sys_menu，逐个对齐。
-- 变更（仅 INSERT，不改历史行、不 DROP / 不 ALTER）：
--   1) 菜单「流程定义」(C)：component=wf/def/index，挂在「审批中心」(3000) 下，perms=wf:def:view；
--   2) 按钮「定义维护」(F)：perms=wf:def:edit；
--   3) 按钮「定义发布」(F)：perms=wf:def:publish。
-- 固定 id 段：3xxx 为工作流域（3000/3100-3103/3200/3300-3301 已占用），
--   本迁移取 3400/3401/3402，已 grep 确认与既有迁移无冲突。
--   超管(role_key=admin)走角色直通，无需 role_menu 记录。
-- 回滚：code/sql/rollback/U20261015093000__wf_def_menu_perms.sql
--       （后端副本：code/backend/yc-api/src/main/resources/db/rollback/R20261015093000__wf_def_menu_perms.rollback.sql）
--       DELETE FROM yc_sys_menu WHERE id IN (3400,3401,3402);
-- ⚠️ 本文件一经 migrate 即不可回改（Flyway 校验和覆盖整个文件，改注释也算改）
-- 说明：本迁移只提交脚本，不在本任务内执行。
-- ============================================================

SET NAMES utf8mb4;

-- ---------- 流程定义（审批中心域） ----------
INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (3400, 3000, '流程定义', 'def', 'wf/def/index', 'wf:def:view',    'C', 1, 40),
  (3401, 3400, '定义维护', NULL,  NULL,           'wf:def:edit',    'F', 1, 1),
  (3402, 3400, '定义发布', NULL,  NULL,           'wf:def:publish', 'F', 1, 2);
