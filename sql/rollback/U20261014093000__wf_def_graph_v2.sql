-- ============================================================
-- 回滚脚本 U20261014093000：撤销「流程定义可视化 + 实例版本锁」
-- 库：由执行侧显式指定（演练 = yc_suite_test；生产 = yc_suite）——本脚本**不含 USE**
-- 执行：Flyway 社区版无 undo，由运维用迁移账号**手工执行**（先备份、后执行、再复验）
-- 对应迁移：code/sql/migration/V20261014093000__wf_def_graph_v2.sql
-- 说明：只撤销本迁移新增的 5 个列。
--   1) yc_wf_instance 去掉 def_version 列 —— **回填进去的版本值随列一并消失**，无残留；
--      回滚后引擎回到「取当前已发布版本」态，在途实例不再锁定，代码侧需同步回退/停用版本锁逻辑。
--   2) yc_wf_def 去掉本迁移新增的 graph_json / publish_by / publish_time / remark。
-- ⚠️ 会丢弃 graph_json（可视化流程图）与 def_version 回填值，执行前请先备份。
-- 顺序：先删 instance 列，再删 def 列（互不依赖，顺序不影响结果）。
-- ============================================================

SET NAMES utf8mb4;

ALTER TABLE yc_wf_instance
  DROP COLUMN def_version;

ALTER TABLE yc_wf_def
  DROP COLUMN remark,
  DROP COLUMN publish_time,
  DROP COLUMN publish_by,
  DROP COLUMN graph_json;
