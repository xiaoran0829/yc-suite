-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261014093000__wf_def_graph_v2.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/
-- ============================================================
-- 迁移脚本 V20261014093000：流程定义可视化 + 实例版本锁（additive，全列可空）
-- 库：由执行侧显式指定（演练 = yc_suite_test；生产 = yc_suite）——本脚本**不含 USE**
-- 背景（P1 流程设计器完整版）：
--   1) 流程定义要支持可视化线性编辑，yc_wf_def 增补 graph_json（节点/连线）
--      与发布审计列 publish_by / publish_time / remark；
--   2) 引擎改为按 (def_key, version) 取定义，新实例启动时把「当时已发布版本」
--      锁进 yc_wf_instance.def_version，新发布不回漂在途实例。
-- 变更（仅 ADD COLUMN + 幂等回填 UPDATE，不改历史行、不改既有列、不 DROP）：
--   yc_wf_def     + graph_json JSON NULL / publish_by BIGINT NULL /
--                   publish_time DATETIME NULL / remark VARCHAR(255) NULL
--   yc_wf_instance + def_version INT NULL
--   存量回填：仅填 def_version IS NULL 且该 def_key 已有已发布(status=1)定义的实例。
-- 边界：全部列均可空，老代码不带新列也能写；回填带 `def_version IS NULL` 守卫，
--       二次执行零变更（幂等）。
-- 回滚：code/sql/rollback/U20261014093000__wf_def_graph_v2.sql
--       （后端副本：code/backend/yc-api/src/main/resources/db/rollback/R20261014093000__wf_def_graph_v2.rollback.sql）
--       DROP 本迁移新增的 5 个列；回滚会一并丢弃 def_version 回填值，执行前先备份。
-- ⚠️ 本文件一经 migrate 即不可回改（Flyway 校验和覆盖整个文件，改注释也算改）
-- 说明：本迁移只提交脚本，不在本任务内执行；migrate 由技术主管在窗口内走 deploy/flyway.sh。
-- ============================================================

SET NAMES utf8mb4;

-- ---------- 1) 流程定义：可视化 + 发布审计 ----------
ALTER TABLE yc_wf_def
  ADD COLUMN graph_json   JSON         NULL COMMENT '可视化流程图（nodes/edges）' AFTER node_json,
  ADD COLUMN publish_by   BIGINT       NULL COMMENT '发布人'                     AFTER status,
  ADD COLUMN publish_time DATETIME     NULL COMMENT '发布时间'                   AFTER publish_by,
  ADD COLUMN remark       VARCHAR(255) NULL COMMENT '备注'                       AFTER publish_time;

-- ---------- 2) 流程实例：版本锁字段 ----------
ALTER TABLE yc_wf_instance
  ADD COLUMN def_version INT NULL COMMENT '发起时锁定的流程定义版本' AFTER def_id;

-- ---------- 3) 存量回填（一次性、幂等）----------
-- 仅填 def_version 为空的实例；每个 def_key 取其当前已发布(status=1)的最高版本。
-- 二次执行时 WHERE def_version IS NULL 已无命中行，天然零变更。
UPDATE yc_wf_instance i
JOIN (
    SELECT def_key, MAX(version) AS version
    FROM yc_wf_def
    WHERE status = 1 AND del_flag = 0
    GROUP BY def_key
) d ON d.def_key = i.def_key
SET i.def_version = d.version
WHERE i.def_version IS NULL;
