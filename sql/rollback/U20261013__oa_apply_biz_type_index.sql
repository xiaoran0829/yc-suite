-- 回滚脚本（手工执行，Flyway 社区版不执行 U 脚本）
-- 对应迁移：V20261013__oa_apply_biz_type_index.sql
USE yc_suite;
ALTER TABLE yc_oa_apply DROP INDEX idx_biz_type_time;
