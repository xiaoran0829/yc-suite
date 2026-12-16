-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216200000__app_gov.sql
-- ============================================================
-- V20261216200000：把新模块注册进应用市场（修「装了没入口」）
--
-- 说明：菜单分组与应用映射。前端 MenuNav 按已装应用显示/隐藏分组。
-- 组 → 应用对应关系：
--   协同办公 → oa
--   政企管理 → gov（本次新增，聚合值班/督查/档案/资产/用车/用品）
--   业务应用 → contract / crm / erp / mes / fin
--   流程设计 → wf
--   系统管理 → 常显（不挂应用）
-- 回滚：DELETE FROM yc_app_install WHERE app_key='gov';
--       DELETE FROM yc_app WHERE app_key='gov';
-- ============================================================

SET NAMES utf8mb4;

INSERT IGNORE INTO yc_app (app_key, app_name, app_desc, icon, color, category, app_type, version, author, required, install_count, view_count, sort, status, create_time) VALUES
('gov', '政企管理', '值班、督查督办、档案、固定资产、用车、办公用品', 'approve', '#0D9488', 'office', 'INTERNAL', 'V1.2', '慧淞信息技术', 0, 0, 64, 75, 1, NOW());

INSERT IGNORE INTO yc_app_install (tenant_id, app_key, version, installed, install_time)
SELECT 0, 'gov', version, 1, NOW() FROM yc_app WHERE app_key = 'gov';

-- 给 oa 应用补上"协同办公"涵盖的新菜单（会议/考勤/公文/日程/知识库/论坛已在 2000 下）
UPDATE yc_app SET app_desc = '公告、审批中心、会议、考勤、公文、日程、知识库、论坛、消息' WHERE app_key = 'oa';
