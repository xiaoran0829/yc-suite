-- ============================================================
-- V20261215110000：用户偏好表（桌面布局/主题）
-- 背景：工作台宫格顺序、跨分组归属、最近使用目前只存 localStorage，
--       换浏览器/换设备就丢。本表把它们落到服务端，多端一致。
-- 回滚：DROP TABLE IF EXISTS yc_sys_user_pref;
-- ============================================================
USE yc_suite;

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_sys_user_pref (
  user_id     BIGINT      NOT NULL COMMENT '用户ID',
  pref_key    VARCHAR(64) NOT NULL COMMENT '偏好键：desktop.layout / theme',
  pref_value  JSON        NULL     COMMENT '偏好值（JSON）',
  update_time DATETIME    NULL,
  PRIMARY KEY (user_id, pref_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户偏好（桌面布局等）';
