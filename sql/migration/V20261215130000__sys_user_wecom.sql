-- ============================================================
-- V20261215130000：用户表补企业微信 userid（消息推送用）
-- 说明：企微应用消息按「成员 UserID」投递，与本地账号不一定同名，故单独存。
-- 注意：
--   ① MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS（MariaDB 语法），迁移只跑一次，直接 ALTER；
--   ② 列名用下划线 wecom_user_id，与 MyBatis-Plus 驼峰映射一致（否则报 Unknown column）。
-- 回滚：ALTER TABLE yc_sys_user DROP COLUMN wecom_user_id;
-- ============================================================
USE yc_suite;

SET NAMES utf8mb4;

ALTER TABLE yc_sys_user
  ADD COLUMN wecom_user_id VARCHAR(64) NULL COMMENT '企业微信成员 UserID（推送用）' AFTER email;
