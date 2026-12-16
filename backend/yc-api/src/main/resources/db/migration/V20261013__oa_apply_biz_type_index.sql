-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261013__oa_apply_biz_type_index.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/
-- ============================================================
-- 迁移脚本 V20261013：OA 申请单按「类型 + 时间」列表查询加索引
-- 库：yc_suite
-- 说明：申请单列表默认按 biz_type 过滤 + apply_time 倒序，既有 idx_status / idx_applicant
--       覆盖不到，数据量上去会全表扫。本迁移只加索引，不改数据、不改结构语义，可安全回滚。
--       执行账号需有 DDL 权限（应用账号 yc_app 无 DDL）。
-- 回滚：DROP INDEX idx_biz_type_time ON yc_oa_apply;
--       回滚文件：code/sql/rollback/U20261013__oa_apply_biz_type_index.sql
-- ============================================================

SET NAMES utf8mb4;

ALTER TABLE yc_oa_apply ADD INDEX idx_biz_type_time (biz_type, apply_time);
