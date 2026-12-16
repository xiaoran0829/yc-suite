-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261217120000__wf_instance_running.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/
-- ============================================================
-- V20261217120000：同一业务单据「进行中实例唯一」约束
--
-- 背景：WorkflowServiceImpl.start() 只做了 @Transactional，没有校验
--   同一 bizType+bizId 是否已有进行中实例。用户双击「提交审批」、
--   或前端重试，会开出两条审批流：两个审批人各收到一份待办，
--   走完各自回写业务状态 —— 采购单可能被重复付款，合同被重复盖章。
--
-- 处理：用 MySQL 8 生成列把「仅进行中唯一」表达出来，再加唯一键：
--   running_key = CASE WHEN status=0 AND biz_id IS NOT NULL AND biz_type IS NOT NULL
--                      THEN CONCAT(tenant_id,':',biz_type,':',biz_id)
--                      ELSE NULL END   （STORED）
--   UNIQUE KEY uk_wf_instance_running (running_key)
--
--   优点：
--   - status 变成非 0（通过/驳回/撤销）时 running_key 自动变 NULL，
--     同一单据可以重新发起，不占唯一性；
--   - 不依赖事务隔离级别，不依赖应用层查重，数据库自己挡；
--   - 没有业务单据的实例（biz_id 为空）不受影响。
--
-- 应用层同时保留一次查重（给出友好 409 文案），数据库这里是最后一道闸。
--
-- 前置检查（结果为 0 行才能继续）：
--   SELECT tenant_id, biz_type, biz_id, COUNT(*) c
--     FROM yc_wf_instance
--    WHERE status = 0 AND biz_id IS NOT NULL AND biz_type IS NOT NULL
--    GROUP BY tenant_id, biz_type, biz_id HAVING c > 1;
--   有重复说明线上已经存在双开的在途实例，需先人工决定保留哪一条。
--
-- 注意：本表实体 WfInstance 不含 running_key 字段，MyBatis 自动映射会忽略该列，
--   不需要改实体；插入/更新时由 MySQL 自己维护。
--
-- 回滚：sql/rollback/U20261217120000__wf_instance_running.rollback.sql
-- ============================================================

SET NAMES utf8mb4;

ALTER TABLE yc_wf_instance
  ADD COLUMN running_key VARCHAR(160)
    GENERATED ALWAYS AS (
      CASE
        WHEN status = 0 AND biz_id IS NOT NULL AND biz_type IS NOT NULL
          THEN CONCAT(tenant_id, ':', biz_type, ':', biz_id)
        ELSE NULL
      END
    ) STORED COMMENT '仅进行中实例的租户+业务键，用于唯一约束',
  ADD UNIQUE KEY uk_wf_instance_running (running_key);
