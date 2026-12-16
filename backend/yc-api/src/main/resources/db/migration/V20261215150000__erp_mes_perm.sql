-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215150000__erp_mes_perm.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/R20261215150000__erp_mes_perm.rollback.sql
-- ============================================================
-- V20261215150000：ERP/MES 写入口权限点（V1.2）
-- 说明：这两个模块原本只有 list 权限，写接口需要独立权限点，
--       演示账号只绑 list，天然只读。
-- 回滚：DELETE FROM yc_sys_menu WHERE id BETWEEN 5001 AND 5010;
-- ============================================================

SET NAMES utf8mb4;

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (7101, 7100, '物料新增', '', NULL, 'erp:material:add',    'F', 1, 1),
  (7102, 7100, '物料编辑', '', NULL, 'erp:material:edit',   'F', 1, 2),
  (7103, 7100, '物料删除', '', NULL, 'erp:material:remove', 'F', 1, 3),
  (6101, 6100, '工单新增', '', NULL, 'mes:order:add',    'F', 1, 1),
  (6102, 6100, '工单编辑', '', NULL, 'mes:order:edit',   'F', 1, 2),
  (6103, 6100, '工单报工', '', NULL, 'mes:order:report', 'F', 1, 3),
  (6104, 6100, '工单删除', '', NULL, 'mes:order:remove', 'F', 1, 4);
