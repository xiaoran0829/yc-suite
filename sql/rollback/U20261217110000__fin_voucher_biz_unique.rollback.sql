-- ============================================================
-- 回滚 U20261217110000：撤销凭证业务幂等约束
-- 对应迁移：sql/migration/V20261217110000__fin_voucher_biz_unique.sql
-- 先删索引再删生成列；不动数据。
-- 注意：若早期试过 UNIQUE 带 status 的版本，这里一并清理残留索引。
-- ============================================================
USE yc_suite;

SET NAMES utf8mb4;

ALTER TABLE yc_fin_voucher DROP INDEX uk_fin_voucher_active_biz;
ALTER TABLE yc_fin_voucher DROP COLUMN active_biz_key;

-- 兼容清理：早期错误设计留下的索引（存在才删）
SET @db := DATABASE();
SET @has_old := (SELECT COUNT(*) FROM information_schema.statistics
                  WHERE table_schema=@db AND table_name='yc_fin_voucher'
                    AND index_name='uk_fin_voucher_biz');
SET @sql := IF(@has_old > 0,
  'ALTER TABLE yc_fin_voucher DROP INDEX uk_fin_voucher_biz',
  'SELECT ''无历史索引 uk_fin_voucher_biz'' AS note');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;
