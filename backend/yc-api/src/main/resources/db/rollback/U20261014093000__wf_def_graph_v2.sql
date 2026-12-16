-- 回滚脚本（手工执行，Flyway 社区版不自动执行 R 脚本）
-- 对应迁移：V20261014093000__wf_def_graph_v2.sql
-- 库：yc_suite（执行时请连到该库）
-- 说明：撤销本次「流程定义可视化 + 实例版本锁」新增 —— 去掉 yc_wf_def 的 graph_json / publish_by / publish_time / remark，
--       去掉 yc_wf_instance 的 def_version。只动本迁移新增的 5 个列，不改历史列、不动其它数据行。
-- ⚠️ 回滚会一并丢弃 graph_json（可视化流程图）与 def_version（版本锁回填值），执行前请先备份；
--       回滚后引擎回到「取当前已发布版本」态，在途实例不再锁定，代码侧需同步回退/停用版本锁逻辑。
-- 顺序：先删 yc_wf_instance.def_version，再删 yc_wf_def 的 4 列（互不依赖，顺序不影响结果）。

SET NAMES utf8mb4;

ALTER TABLE yc_wf_instance
  DROP COLUMN def_version;

ALTER TABLE yc_wf_def
  DROP COLUMN remark,
  DROP COLUMN publish_time,
  DROP COLUMN publish_by,
  DROP COLUMN graph_json;
