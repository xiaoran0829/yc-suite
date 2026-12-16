-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215160000__erp_stock.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/R20261215160000__erp_stock.rollback.sql
-- ============================================================
-- V20261215160000：进销存库存（仓库种子 + 权限点 + 库存菜单）
-- 说明：V1.2 开放库存查询与手工入库；仓库先给一个默认主仓库，
--       客户可自行增删（V1.3 前仍是单仓）。
-- 回滚：DELETE FROM yc_sys_menu WHERE id IN (7104,7105,7106);
--       DELETE FROM yc_erp_warehouse WHERE wh_code='WH01';
-- ============================================================

SET NAMES utf8mb4;

-- 默认仓库
INSERT IGNORE INTO yc_erp_warehouse (id, wh_name, wh_code, address, status)
VALUES (1, '主仓库', 'WH01', '厂区一号库', 1);

-- 库存菜单 + 权限点
INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (7104, 7000, '库存查询', 'stock', 'erp/StockList', 'erp:stock:list', 'C', 1, 2),
  (7105, 7104, '手工入库', '',    NULL,             'erp:stock:in',   'F', 1, 1);
