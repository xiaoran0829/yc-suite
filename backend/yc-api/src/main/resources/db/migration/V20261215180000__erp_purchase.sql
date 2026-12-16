-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215180000__erp_purchase.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/R20261215180000__erp_purchase.rollback.sql
-- ============================================================
-- V20261215180000：采购单（菜单 + 权限点 + 示例供应商）
-- 回滚：DELETE FROM yc_sys_menu WHERE id IN (7107,7108,7109,7110);
--       DELETE FROM yc_erp_supplier WHERE supplier_no='S-001';
-- ============================================================

SET NAMES utf8mb4;

-- 示例供应商（客户可自行维护）
INSERT IGNORE INTO yc_erp_supplier (id, supplier_no, supplier_name, contact, mobile, status, tenant_id, create_time, del_flag)
VALUES (1, 'S-001', '重庆恒达金属材料有限公司', '王经理', '13800138000', 1, 0, now(), 0);

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (7107, 7000, '采购订单', 'purchase', 'erp/PurchaseList', 'erp:purchase:list',    'C', 1, 3),
  (7108, 7107, '采购新增', '',       NULL,               'erp:purchase:add',     'F', 1, 1),
  (7109, 7107, '采购编辑', '',       NULL,               'erp:purchase:edit',    'F', 1, 2),
  (7110, 7107, '采购收货', '',       NULL,               'erp:purchase:receive', 'F', 1, 3);
