-- ============================================================
-- 回滚脚本 U20261015180000：撤销「OA 一期 M1 图引擎 任务/记录/实例 扩展列」
-- 库：由执行侧显式指定（演练 = yc_suite_test；生产 = yc_suite）——本脚本**不含 USE**
-- 执行：Flyway 社区版无 undo，由运维用迁移账号**手工执行**（先备份、后执行、再复验）
-- 对应迁移：code/sql/migration/V20261015180000__wf_task_record_graph.sql
-- 说明：只撤销本迁移新增的 5 个列（yc_wf_task 3 + yc_wf_record 1 + yc_wf_instance 1）。
-- ⚠️ 会丢弃已写入的 node_key / sign_group / parent_node_key / vars_json 数据，执行前请先备份。
-- 顺序：先删子表列（task/record），再删实例列（互不依赖，顺序不影响结果）。
-- ============================================================

SET NAMES utf8mb4;

ALTER TABLE yc_wf_task
  DROP COLUMN parent_node_key,
  DROP COLUMN sign_group,
  DROP COLUMN node_key;

ALTER TABLE yc_wf_record
  DROP COLUMN node_key;

ALTER TABLE yc_wf_instance
  DROP COLUMN vars_json;
