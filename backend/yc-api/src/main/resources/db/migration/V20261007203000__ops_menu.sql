-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261007203000__ops_menu.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/
-- ============================================================
-- 迁移脚本 V20261007203000：新增「运维台」菜单与只读权限
-- 库：yc_suite
-- 背景：技术线需要只看不写的健康总览入口（JVM / 线程 / 日志尾部 / 库统计）。
-- 变更（仅 INSERT，不改历史迁移、不做 DDL/DML 之外的任何动作）：
--   1) 新增菜单「运维台」（C）：component=system/OpsConsole，挂在「系统管理」(1000) 下。
--   2) 新增权限行「运维查看」（F）：perms=system:ops:view，与后端
--      @PreAuthorize("@ss.hasPermi('system:ops:view')") 对齐。
-- 固定 id 段：6xxx（此前 1xxx~5xxx 已占用，6xxx 未被任何迁移使用，已 grep 确认无冲突）。
-- 超管(role_key=admin)走角色直通，不需要 role_menu 记录。
-- 回滚：code/sql/rollback/U20261007203000__ops_menu.sql（按 id 删除，仅删本迁移写入的行）。
-- ============================================================

SET NAMES utf8mb4;

-- ---------- 运维台（系统管理域） ----------
INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (6200, 1000, '运维台', 'ops', 'system/OpsConsole', NULL, 'C', 1, 70),
  (6201, 6200, '运维查看', NULL, NULL, 'system:ops:view', 'F', 1, 1);
