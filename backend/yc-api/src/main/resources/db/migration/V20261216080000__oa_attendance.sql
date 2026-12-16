-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216080000__oa_attendance.sql
-- ============================================================
-- V20261216080000：考勤管理（B2 政企刚需之二）
--
-- 功能：签到签退、我的考勤、部门考勤统计、异常判定（迟到/早退/缺卡）
-- 简化口径：固定班次 09:00–18:00，午休 12:00–13:30 不计入工时；后续可扩排班表。
-- 回滚：DROP TABLE yc_attendance; DELETE FROM yc_sys_menu WHERE id BETWEEN 8210 AND 8214;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_attendance (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  user_id     BIGINT NOT NULL,
  dept_id     BIGINT NULL,
  work_date   DATE   NOT NULL COMMENT '考勤日期',
  check_in    DATETIME NULL COMMENT '签到时间',
  check_out   DATETIME NULL COMMENT '签退时间',
  work_minutes INT    NOT NULL DEFAULT 0 COMMENT '实际工时（分钟，扣午休）',
  status      VARCHAR(16) NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL 正常 / LATE 迟到 / EARLY 早退 / ABSENT 缺卡 / LEAVE 请假 / TRAVEL 出差',
  remark      VARCHAR(255) NULL,
  tenant_id   BIGINT NOT NULL DEFAULT 0,
  create_time DATETIME NULL,
  update_time DATETIME NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_date (tenant_id, user_id, work_date),
  KEY idx_date (tenant_id, work_date),
  KEY idx_dept (dept_id, work_date)
) COMMENT='考勤记录';

-- 菜单
INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8210, 2000, '考勤管理', 'attendance', 'oa/AttendanceList', 'oa:att:list',   'C', 1, 4),
  (8211, 8210, '打卡',     '',           NULL,                'oa:att:check',  'F', 1, 1),
  (8212, 8210, '补卡申请', '',           NULL,                'oa:att:fix',    'F', 1, 2),
  (8213, 8210, '考勤统计', 'stat',       'oa/AttendanceStat', 'oa:att:stat',   'F', 1, 3);
