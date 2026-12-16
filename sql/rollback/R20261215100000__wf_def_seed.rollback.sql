-- ============================================================
-- 回滚 R20261215100000：撤销流程定义种子（V1.1 种子）
-- 对应迁移：sql/migration/V20261215100000__wf_def_seed.sql
--
-- 修复记录（2026-12-14，回滚演练发现）：
--   原脚本 WHERE 里带 `remark LIKE 'V1.1 种子%'`，但 yc_wf_def 表
--   没有 remark 列，逆序回滚时直接 ERROR 1054，等于这个迁移根本回滚不了。
--   现改为只按 def_key + version 精确匹配，不动人工创建的版本。
-- ============================================================
USE yc_suite;

SET NAMES utf8mb4;

DELETE FROM yc_wf_def
 WHERE version = 1
   AND def_key IN ('contract_approve', 'oa_apply_common', 'purchase_approve');
