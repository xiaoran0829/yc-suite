-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216150000__oa_asset.sql
-- ============================================================
-- V20261216150000：固定资产（B6-1）
--
-- 功能：资产台账、领用/归还、调拨、维修、报废、折旧计算
-- 折旧：直线法，月折旧 =（原值 − 残值率×原值）/ 折旧月数
-- 回滚：DROP TABLE yc_asset_change; DROP TABLE yc_asset;
--       DELETE FROM yc_sys_menu WHERE id BETWEEN 8280 AND 8286;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_asset (
  id             BIGINT NOT NULL AUTO_INCREMENT,
  asset_no       VARCHAR(64)  NOT NULL COMMENT '资产编号 ZC2026120001',
  asset_name     VARCHAR(200) NOT NULL COMMENT '资产名称',
  category       VARCHAR(32)  NOT NULL DEFAULT 'EQ' COMMENT 'EQ 设备 / IT 电脑 / FURN 家具 / VEH 车辆 / OTHER',
  spec           VARCHAR(255) NULL COMMENT '规格型号',
  purchase_date  DATE         NULL COMMENT '购置日期',
  original_value DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '原值',
  residual_rate  DECIMAL(5,2) NOT NULL DEFAULT 5.00 COMMENT '残值率 %',
  useful_months  INT          NOT NULL DEFAULT 60 COMMENT '折旧月数',
  dept_id        BIGINT       NULL COMMENT '使用部门',
  keeper_id      BIGINT       NULL COMMENT '使用人',
  location       VARCHAR(128) NULL COMMENT '存放地点',
  status         TINYINT      NOT NULL DEFAULT 0 COMMENT '0 在库 1 在用 2 维修中 3 已报废 4 已调拨',
  remark         VARCHAR(500) NULL,
  tenant_id      BIGINT       NOT NULL DEFAULT 0,
  create_by      BIGINT       NULL,
  create_time    DATETIME     NULL,
  update_time    DATETIME     NULL,
  del_flag       TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_asset_no (asset_no),
  KEY idx_category (category),
  KEY idx_status (tenant_id, status)
) COMMENT='固定资产台账';

CREATE TABLE IF NOT EXISTS yc_asset_change (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  asset_id    BIGINT NOT NULL,
  action      VARCHAR(16) NOT NULL COMMENT 'RECEIVE 领用 / RETURN 归还 / TRANSFER 调拨 / REPAIR 维修 / SCRAP 报废',
  from_dept_id BIGINT NULL,
  to_dept_id  BIGINT NULL,
  from_user_id BIGINT NULL,
  to_user_id  BIGINT NULL,
  change_date DATE NOT NULL,
  amount      DECIMAL(18,2) NULL COMMENT '涉及金额（维修费/报废残值）',
  remark      VARCHAR(500) NULL,
  operator_id BIGINT NULL,
  create_time DATETIME NULL,
  PRIMARY KEY (id),
  KEY idx_asset (asset_id)
) COMMENT='资产变动记录';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8280, 2000, '固定资产', 'asset', 'oa/AssetList', 'oa:asset:list',  'C', 1, 9),
  (8281, 8280, '新增资产', '',      NULL,           'oa:asset:add',   'F', 1, 1),
  (8282, 8280, '编辑',     '',      NULL,           'oa:asset:edit',  'F', 1, 2),
  (8283, 8280, '领用归还', '',      NULL,           'oa:asset:use',   'F', 1, 3),
  (8284, 8280, '调拨',     '',      NULL,           'oa:asset:transfer','F',1, 4),
  (8285, 8280, '维修',     '',      NULL,           'oa:asset:repair','F', 1, 5),
  (8286, 8280, '报废',     '',      NULL,           'oa:asset:scrap', 'F', 1, 6);

-- 预置几类资产分类参考（不建表，直接用常量）
