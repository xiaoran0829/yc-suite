-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215100000__wf_def_seed.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/R20261215100000__wf_def_seed.rollback.sql
-- ============================================================
-- V20261215100000：流程定义种子（V1.1-W1）
-- 库：yc_suite  引擎：InnoDB  字符集：utf8mb4
-- 背景：线上 yc_wf_def 为 0 行，59 个在途实例 def_id 全 NULL（孤儿实例），
--       5 条待办点"同意"会命中 409 DEF_MISSING。本脚本灌入 3 条可用定义，
--       使 findLatestPublishedDef(def_key) 能命中，孤儿实例动作恢复。
-- 幂等：按 def_key+version 判重，重复执行不新增。
-- 回滚：DELETE FROM yc_wf_def WHERE def_key IN ('contract_approve','oa_apply_common','purchase_approve') AND version=1;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO yc_wf_def
  (def_name, def_key, biz_type, version, status, publish_by, publish_time, remark, node_json, graph_json, tenant_id, create_by, create_time, del_flag)
SELECT '合同审批流程', 'contract_approve', 'contract', 1, 1, 1, NOW(),
       'V1.1 种子：部门负责人 → 财务复核',
       '[{"nodeName":"部门负责人审批","assigneeType":"dept_leader","assigneeValue":null},{"nodeName":"财务复核","assigneeType":"role","assigneeValue":2}]',
       NULL, 0, 1, NOW(), 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM yc_wf_def WHERE def_key='contract_approve' AND version=1 AND del_flag=0);

INSERT INTO yc_wf_def
  (def_name, def_key, biz_type, version, status, publish_by, publish_time, remark, node_json, graph_json, tenant_id, create_by, create_time, del_flag)
SELECT 'OA通用审批流程', 'oa_apply_common', 'oa_apply', 1, 1, 1, NOW(),
       'V1.1 种子：直属上级审批',
       '[{"nodeName":"直属上级审批","assigneeType":"dept_leader","assigneeValue":null}]',
       NULL, 0, 1, NOW(), 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM yc_wf_def WHERE def_key='oa_apply_common' AND version=1 AND del_flag=0);

INSERT INTO yc_wf_def
  (def_name, def_key, biz_type, version, status, publish_by, publish_time, remark, node_json, graph_json, tenant_id, create_by, create_time, del_flag)
SELECT '采购审批流程', 'purchase_approve', 'purchase', 1, 1, 1, NOW(),
       'V1.1 种子：部门负责人审批',
       '[{"nodeName":"部门负责人审批","assigneeType":"dept_leader","assigneeValue":null}]',
       NULL, 0, 1, NOW(), 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM yc_wf_def WHERE def_key='purchase_approve' AND version=1 AND del_flag=0);
