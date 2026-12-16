-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215220000__erp_sales.sql
-- 回滚：见 code/sql/rollback/R20261215220000__erp_sales.rollback.sql
-- ============================================================
-- V20261215220000：销售订单（销售 → 出库 → 库存）
-- 说明：与采购对称。下单 → 出库（校验库存）→ 扣减库存 + 写 SALES 流水。
-- 回滚：DROP TABLE yc_erp_sales_item; DROP TABLE yc_erp_sales;
--       DELETE FROM yc_sys_menu WHERE id IN (7112,7113,7114,7115);
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_erp_sales (
  id            BIGINT NOT NULL AUTO_INCREMENT,
  order_no      VARCHAR(64)  NOT NULL COMMENT '销售单号',
  customer_id   BIGINT       NOT NULL COMMENT '客户',
  total_amount  DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '订单金额',
  status        TINYINT      NOT NULL DEFAULT 0 COMMENT '0草稿 1待出库 2部分出库 3已完成 4已取消',
  order_date    DATE         NULL COMMENT '下单日期',
  expect_date   DATE         NULL COMMENT '预计发货',
  remark        VARCHAR(500) NULL,
  tenant_id     BIGINT       NOT NULL DEFAULT 0,
  create_by     BIGINT       NULL,
  create_time   DATETIME     NULL,
  update_by     BIGINT       NULL,
  update_time   DATETIME     NULL,
  del_flag      TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_sales_no (order_no),
  KEY idx_customer (customer_id),
  KEY idx_status (status)
) COMMENT='销售订单';

CREATE TABLE IF NOT EXISTS yc_erp_sales_item (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  sales_id     BIGINT       NOT NULL COMMENT '销售单',
  material_id  BIGINT       NOT NULL COMMENT '物料',
  qty          DECIMAL(18,4) NOT NULL COMMENT '订购数量',
  shipped_qty  DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '已出库数量',
  price        DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '单价',
  amount       DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '行金额',
  PRIMARY KEY (id),
  KEY idx_sales (sales_id)
) COMMENT='销售订单明细';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (7112, 7000, '销售订单', 'sales', 'erp/SalesList',   'erp:sales:list',    'C', 1, 5),
  (7113, 7112, '销售新增', '',      NULL,               'erp:sales:add',     'F', 1, 1),
  (7114, 7112, '销售编辑', '',      NULL,               'erp:sales:edit',    'F', 1, 2),
  (7115, 7112, '销售出库', '',      NULL,               'erp:sales:ship',    'F', 1, 3);
