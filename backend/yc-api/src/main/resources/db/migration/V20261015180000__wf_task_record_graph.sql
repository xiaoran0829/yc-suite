-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261015180000__wf_task_record_graph.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/
-- ============================================================
-- 迁移脚本 V20261015180000：OA 一期 M1 图引擎 任务/记录/实例 扩展列（additive，全列可空）
-- 库：由执行侧显式指定（演练 = yc_suite_test；生产 = yc_suite）——本脚本**不含 USE**
-- 背景（OA 一期 M1 图引擎）：
--   引擎改为按稳定 node_key 定位节点（修 W7）；会签需 sign_group 分组、退回需 parent_node_key；
--   流转记录补 node_key 以便按图节点回溯；流程变量（ctx）快照落 yc_wf_instance.vars_json。
-- 变更（仅 ADD COLUMN，不改历史行、不改既有列、不 DROP）：
--   yc_wf_task     + node_key VARCHAR(64) NULL / sign_group VARCHAR(64) NULL / parent_node_key VARCHAR(64) NULL
--   yc_wf_record   + node_key VARCHAR(64) NULL
--   yc_wf_instance + vars_json JSON NULL
-- 边界：全部列可空，老代码不带新列也能读写，存量行不受影响；本迁移**无回填**。
--       二次执行会因列已存在报错，故由 Flyway 版本表保证仅执行一次。
-- 回滚：code/sql/rollback/U20261015180000__wf_task_record_graph.sql
--       （后端副本：code/backend/yc-api/src/main/resources/db/rollback/R20261015180000__wf_task_record_graph.rollback.sql）
-- ⚠️ 本文件一经 migrate 即不可回改（Flyway 校验和覆盖整个文件，改注释也算改）
-- 说明：本迁移只提交脚本，不在本任务内执行；migrate 由技术主管在窗口内走 deploy/flyway.sh。
-- ============================================================

SET NAMES utf8mb4;

-- ---------- 1) 待办任务：图节点定位 + 会签分组 + 来源节点 ----------
ALTER TABLE yc_wf_task
  ADD COLUMN node_key        VARCHAR(64) NULL COMMENT '图节点 key（引擎按 key 定位）'        AFTER node_name,
  ADD COLUMN sign_group      VARCHAR(64) NULL COMMENT '会签分组 <nodeKey>#<activationSeq>'  AFTER node_key,
  ADD COLUMN parent_node_key VARCHAR(64) NULL COMMENT '来源节点 key（退回用，M1 仅落列）'    AFTER sign_group;

-- ---------- 2) 流转记录：按图节点回溯 ----------
ALTER TABLE yc_wf_record
  ADD COLUMN node_key VARCHAR(64) NULL COMMENT '图节点 key' AFTER node_name;

-- ---------- 3) 流程实例：流程变量快照（ctx 载体）----------
ALTER TABLE yc_wf_instance
  ADD COLUMN vars_json JSON NULL COMMENT '流程变量快照（ctx 载体，M1 新增）' AFTER def_version;
