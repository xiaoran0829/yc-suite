-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216170000__oa_supply.sql
-- ============================================================
-- V20261216170000：办公用品（B6-3）
--
-- 功能：用品台账、入库、领用、低库存预警、领用记录
-- 回滚：DROP TABLE yc_supply_record; DROP TABLE yc_supply;
--       DELETE FROM yc_sys_menu WHERE id BETWEEN 8300 AND 8304;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_supply (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  supply_no    VARCHAR(64)  NOT NULL COMMENT '用品编号 YP0001',
  supply_name  VARCHAR(200) NOT NULL COMMENT '用品名称',
  category     VARCHAR(32)  NOT NULL DEFAULT 'OFFICE' COMMENT 'OFFICE 办公 / CLEAN 清洁 / IT IT耗材 / OTHER',
  spec         VARCHAR(255) NULL COMMENT '规格',
  unit         VARCHAR(16)  NOT NULL DEFAULT '个' COMMENT '单位',
  qty          DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '库存数量',
  safe_qty     DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '安全库存',
  price        DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '参考单价',
  location     VARCHAR(128) NULL COMMENT '存放位置',
  status       TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常 0 停用',
  tenant_id    BIGINT       NOT NULL DEFAULT 0,
  create_time  DATETIME     NULL,
  update_time  DATETIME     NULL,
  del_flag     TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_supply_no (supply_no),
  KEY idx_category (category)
) COMMENT='办公用品台账';

CREATE TABLE IF NOT EXISTS yc_supply_record (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  supply_id   BIGINT NOT NULL,
  action      VARCHAR(16) NOT NULL COMMENT 'IN 入库 / OUT 领用',
  qty         DECIMAL(12,2) NOT NULL,
  before_qty  DECIMAL(12,2) NOT NULL DEFAULT 0,
  after_qty   DECIMAL(12,2) NOT NULL DEFAULT 0,
  user_id     BIGINT NULL COMMENT '领用人/经办人',
  dept_id     BIGINT NULL,
  record_date DATE NOT NULL,
  remark      VARCHAR(255) NULL,
  operator_id BIGINT NULL,
  create_time DATETIME NULL,
  PRIMARY KEY (id),
  KEY idx_supply (supply_id),
  KEY idx_date (record_date)
) COMMENT='用品出入库记录';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8300, 2000, '办公用品', 'supply', 'oa/SupplyList', 'oa:sup:list',  'C', 1, 11),
  (8301, 8300, '新增用品', '',       NULL,            'oa:sup:add',   'F', 1, 1),
  (8302, 8300, '入库',     '',       NULL,            'oa:sup:in',    'F', 1, 2),
  (8303, 8300, '领用',     '',       NULL,            'oa:sup:out',   'F', 1, 3);

-- 预置常用用品
INSERT IGNORE INTO yc_supply (supply_no, supply_name, category, spec, unit, qty, safe_qty, price, location, status, tenant_id, create_time) VALUES
('YP0001', 'A4 复印纸',     'OFFICE', '70g 500张/包', '包', 50, 20, 25.00, '库房A架', 1, 0, NOW()),
('YP0002', '签字笔',        'OFFICE', '0.5mm 黑',     '支', 120, 50, 2.50, '库房A架', 1, 0, NOW()),
('YP0003', '文件夹',        'OFFICE', 'A4 双夹',      '个', 30, 10, 8.00,  '库房A架', 1, 0, NOW()),
('YP0004', '硒鼓',          'IT',     'HP CF218A',    '个', 3,  5, 280.00, '库房B架', 1, 0, NOW()),
('YP0005', '垃圾袋',        'CLEAN',  '45×50cm',      '卷', 15, 10, 6.00,  '库房C架', 1, 0, NOW());
