-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261005210000__crm_opportunity_dept_id.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/
-- ============================================================
-- 迁移脚本 V20261005210000：商机表补数据权限部门列 `dept_id`
-- 库：由执行侧显式指定（演练 = yc_suite_test；生产 = yc_suite）——本脚本**不含 USE**
-- 目的：`yc_crm_opportunity` 无部门列 → 商机全路径无法套 `@DataScope`（M3-2 权限出口缺口 A）
-- 回滚：code/sql/rollback/U20261005210000__crm_opportunity_dept_id.sql
-- 幂等性：ALTER 仅 migrate 一次；**回填只更新 `dept_id IS NULL` 的行，可重复执行**
-- NULL 规则：`owner_id` 为空 或 归属人无部门 → `dept_id` 保持 NULL；
--           该类行不参与「按部门」过滤（「本人」口径仍按 `owner_id` 命中）。
--           是否需要为 NULL 行兜底归口，由业务/产品负责人 另定（本脚本不动业务归属）。
-- ⚠️ 本文件一经 migrate 即不可回改（Flyway 校验和覆盖整个文件，改注释也算改）
-- ============================================================

-- [1] 结构：新增部门列 + 索引（AFTER owner_id，与 yc_crm_customer 同形）
ALTER TABLE yc_crm_opportunity
  ADD COLUMN dept_id BIGINT NULL COMMENT '归属部门（数据权限）' AFTER owner_id,
  ADD KEY idx_opp_dept (dept_id);

-- [2] 回填：按归属人（owner_id）关联用户表取部门，仅填 NULL（幂等可重跑）
UPDATE yc_crm_opportunity o
  JOIN yc_sys_user u ON u.id = o.owner_id
   SET o.dept_id = u.dept_id
 WHERE o.dept_id IS NULL
   AND o.owner_id IS NOT NULL
   AND u.dept_id IS NOT NULL;
