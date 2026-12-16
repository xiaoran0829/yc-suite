-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216160000__oa_vehicle.sql
-- ============================================================
-- V20261216160000：用车管理（B6-2）
--
-- 功能：车辆台账（保险/年检到期提醒）、用车申请、派车、归队登记、里程统计
-- 回滚：DROP TABLE yc_vehicle_apply; DROP TABLE yc_vehicle;
--       DELETE FROM yc_sys_menu WHERE id BETWEEN 8290 AND 8295;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_vehicle (
  id             BIGINT NOT NULL AUTO_INCREMENT,
  plate_no       VARCHAR(32)  NOT NULL COMMENT '车牌号',
  model          VARCHAR(100) NULL COMMENT '车型',
  seats          INT          NOT NULL DEFAULT 5 COMMENT '座位数',
  driver_id      BIGINT       NULL COMMENT '常任司机',
  dept_id        BIGINT       NULL COMMENT '所属部门',
  current_mileage DECIMAL(12,1) NOT NULL DEFAULT 0 COMMENT '当前里程 km',
  insurance_due  DATE         NULL COMMENT '保险到期',
  inspection_due DATE         NULL COMMENT '年检到期',
  /** 0 空闲 1 出车 2 维修 3 停用 */
  status         TINYINT      NOT NULL DEFAULT 0,
  remark         VARCHAR(500) NULL,
  tenant_id      BIGINT       NOT NULL DEFAULT 0,
  create_time    DATETIME     NULL,
  update_time    DATETIME     NULL,
  del_flag       TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_plate (tenant_id, plate_no),
  KEY idx_status (status)
) COMMENT='车辆台账';

CREATE TABLE IF NOT EXISTS yc_vehicle_apply (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  apply_no     VARCHAR(32)  NOT NULL COMMENT '用车单号 YC202612-0001',
  applicant_id BIGINT       NOT NULL COMMENT '申请人',
  dept_id      BIGINT       NULL,
  reason       VARCHAR(200) NOT NULL COMMENT '用车事由',
  destination  VARCHAR(200) NOT NULL COMMENT '目的地',
  start_time   DATETIME     NOT NULL,
  end_time     DATETIME     NOT NULL,
  passengers   INT          NOT NULL DEFAULT 1 COMMENT '随行人数',
  vehicle_id   BIGINT       NULL COMMENT '指派车辆',
  driver_id    BIGINT       NULL COMMENT '司机',
  /** 0 待派车 1 已派车 2 出车中 3 已归队 4 已取消 */
  status       TINYINT      NOT NULL DEFAULT 0,
  dispatcher_id BIGINT      NULL COMMENT '派车人',
  dispatch_time DATETIME    NULL,
  return_time  DATETIME     NULL COMMENT '归队时间',
  mileage      DECIMAL(12,1) NULL COMMENT '本次里程',
  remark       VARCHAR(500) NULL,
  tenant_id    BIGINT       NOT NULL DEFAULT 0,
  create_time  DATETIME     NULL,
  update_time  DATETIME     NULL,
  del_flag     TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_apply_no (apply_no),
  KEY idx_applicant (applicant_id),
  KEY idx_vehicle (vehicle_id, start_time),
  KEY idx_status (tenant_id, status)
) COMMENT='用车申请';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8290, 2000, '用车管理', 'vehicle', 'oa/VehicleList', 'oa:veh:list',   'C', 1, 10),
  (8291, 8290, '车辆台账', '',        NULL,             'oa:veh:add',    'F', 1, 1),
  (8292, 8290, '用车申请', '',        NULL,             'oa:veh:apply',  'F', 1, 2),
  (8293, 8290, '派车',     '',        NULL,             'oa:veh:dispatch','F',1, 3),
  (8294, 8290, '归队登记', '',        NULL,             'oa:veh:return', 'F', 1, 4);
