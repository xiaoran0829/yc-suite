-- ============================================================
-- 回滚 U20261217120000：撤销「进行中实例唯一」约束
-- 对应迁移：sql/migration/V20261217120000__wf_instance_running.sql
-- 先删索引再删生成列；不动数据行。
-- ============================================================
USE yc_suite;

SET NAMES utf8mb4;

ALTER TABLE yc_wf_instance DROP INDEX uk_wf_instance_running;
ALTER TABLE yc_wf_instance DROP COLUMN running_key;
