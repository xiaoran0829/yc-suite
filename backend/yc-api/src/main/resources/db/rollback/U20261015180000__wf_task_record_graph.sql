-- 回滚脚本（手工执行，Flyway 社区版不自动执行 R 脚本）
-- 对应迁移：V20261015180000__wf_task_record_graph.sql
-- 库：yc_suite（执行时请连到该库）
-- 说明：撤销本次「OA 一期 M1 图引擎 任务/记录/实例 扩展列」新增 —— 去掉 yc_wf_task 的 node_key / sign_group / parent_node_key，
--       去掉 yc_wf_record 的 node_key，去掉 yc_wf_instance 的 vars_json。只动本迁移新增的 5 个列，不改历史列、不动其它数据行。
-- ⚠️ 回滚会一并丢弃已写入的 node_key / sign_group / parent_node_key / vars_json，执行前请先备份。
-- 顺序：先删 yc_wf_task / yc_wf_record 列，再删 yc_wf_instance 列（互不依赖，顺序不影响结果）。

SET NAMES utf8mb4;

ALTER TABLE yc_wf_task
  DROP COLUMN parent_node_key,
  DROP COLUMN sign_group,
  DROP COLUMN node_key;

ALTER TABLE yc_wf_record
  DROP COLUMN node_key;

ALTER TABLE yc_wf_instance
  DROP COLUMN vars_json;
