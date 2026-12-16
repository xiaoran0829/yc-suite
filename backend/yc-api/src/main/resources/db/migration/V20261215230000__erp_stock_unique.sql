-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215230000__erp_stock_unique.sql
-- ============================================================
-- V20261215230000：库存行唯一化（数据修复）
--
-- 背景：早期入库把 batch_no 写成 NULL，MySQL 唯一索引对多个 NULL 不生效，
--       导致同一「物料+仓库+批次」出现多条库存行，出库按批定位时查不准。
--
-- 处理：NULL → 空字符串；重复行数量求和到 id 最小的那行，其余删除。
-- 唯一索引 uk_stock(material_id, warehouse_id, batch_no) 已在建表时创建，
-- 生产库的 yc_app 账号无 ALTER 权限，故本脚本不含 DDL。
--
-- 回滚：数据合并不可逆，需从备份恢复。
-- ============================================================

SET NAMES utf8mb4;

-- 1. NULL → 空字符串
UPDATE yc_erp_stock SET batch_no = '' WHERE batch_no IS NULL;

-- 2. 重复行合并（数量求和到 keep_id，再删其余）
UPDATE yc_erp_stock s
JOIN (
  SELECT MIN(id) AS keep_id, material_id, warehouse_id, batch_no, SUM(qty) AS total_qty
  FROM yc_erp_stock
  GROUP BY material_id, warehouse_id, batch_no
  HAVING COUNT(*) > 1
) d ON s.id = d.keep_id
SET s.qty = d.total_qty;

DELETE s FROM yc_erp_stock s
JOIN (
  SELECT MIN(id) AS keep_id, material_id, warehouse_id, batch_no
  FROM yc_erp_stock
  GROUP BY material_id, warehouse_id, batch_no
  HAVING COUNT(*) > 1
) d ON s.material_id = d.material_id
   AND s.warehouse_id = d.warehouse_id
   AND s.batch_no = d.batch_no
WHERE s.id <> d.keep_id;
