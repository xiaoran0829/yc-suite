-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261007210000__six_module_menu.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/U20261007210000__six_module_menu.sql
-- ============================================================
-- 迁移脚本 V20261007210000：六模块菜单补齐（MES / ERP，additive）
-- 库：yc_suite
-- 背景：CRM / OA / 合同 / 工作流 四模块菜单已在 V20261005190000 落库；
--       MES、ERP 此前无任何菜单入口，管理端「进不去、看不到列表」。
-- 本迁移只补这两模块的 目录(M) + 菜单(C) 行，perms 与后端
--       @PreAuthorize 逐个对齐：
--         mes:order:list    ↔ MesOrderController#page  (/api/v1/mes/orders)
--         erp:material:list ↔ ErpItemController#page   (/api/v1/erp/items)
-- 边界：仅 INSERT，不改历史行、不 DROP / 不 ALTER；
--       超管 role_key=admin 走角色直通，无需 role_menu 记录。
-- 固定 id 段：6xxx 生产制造(MES) / 7xxx 进销存(ERP)，便于回滚与后续引用。
-- 回滚：见本文件头部回滚块 / code/sql/rollback/U20261007210000__six_module_menu.sql
--       （DELETE FROM yc_sys_menu WHERE id IN (6000,6100,7000,7100);）
-- ============================================================

SET NAMES utf8mb4;

-- ---------- 生产制造（MES） ----------
INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (6000, 0, '生产制造', '/mes', NULL, NULL, 'M', 1, 60),
  (6100, 6000, '生产工单', 'workorder', 'mes/WorkorderList', 'mes:order:list', 'C', 1, 10);

-- ---------- 进销存（ERP） ----------
INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (7000, 0, '进销存', '/erp', NULL, NULL, 'M', 1, 70),
  (7100, 7000, '物料资料', 'material', 'erp/MaterialList', 'erp:material:list', 'C', 1, 10);
