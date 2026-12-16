-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215130000__sys_user_wecom.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/R20261215130000__sys_user_wecom.rollback.sql
-- ============================================================
-- V20261215130000：用户表补企业微信 userid（消息推送用）
-- 说明：企微应用消息按「成员 UserID」投递，与本地账号不一定同名，故单独存。
-- 注意：
--   ① MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS（MariaDB 语法），迁移只跑一次，直接 ALTER；
--   ② 列名用下划线 wecom_user_id，与 MyBatis-Plus 驼峰映射一致（否则报 Unknown column）。
-- 回滚：ALTER TABLE yc_sys_user DROP COLUMN wecom_user_id;
-- ============================================================

SET NAMES utf8mb4;

ALTER TABLE yc_sys_user
  ADD COLUMN wecom_user_id VARCHAR(64) NULL COMMENT '企业微信成员 UserID（推送用）' AFTER email;
