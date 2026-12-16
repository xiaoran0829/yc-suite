-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261217110000__fin_voucher_biz_unique.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/
-- ============================================================
-- V20261217110000：业务单据 → 凭证的数据库级幂等约束（生成列版）
--
-- 背景：autoGenerate 靠 `selectCount(biz_type,biz_id) > 0` 判重再插入，
--   查重与插入之间有缺口，并发（双击「生成凭证」、ERP 重试回调）
--   会同时通过查重，各插一张 —— 同一张采购单两张凭证。
--
-- 第一版设计（已废弃，勿回退）：
--   UNIQUE(tenant_id, biz_type, biz_id, status)
--   GPT 复核指出三处硬伤：
--     1) 凭证从草稿(0) 变审核(1) 时，旧行唯一性被释放 → 可再生成一张；
--     2) 红冲若先插 status=2 的红冲凭证，会与原凭证(status=2) 撞键；
--     3) 与「红冲后重新生成」的注释语义相反。
--
-- 现方案：生成列 only「有效凭证」占键
--   active_biz_key = CASE WHEN status <> 3 AND biz_id IS NOT NULL AND biz_type IS NOT NULL
--                         THEN CONCAT(tenant_id,':',biz_type,':',biz_id) ELSE NULL END  (STORED)
--   UNIQUE KEY uk_fin_voucher_active_biz (active_biz_key)
--   * 草稿/审核/记账 都占键 → 状态流转不释放，杜绝二次生成
--   * 作废(3) 时自动变 NULL → 允许对同一单据重新生成
--   * 红冲凭证由代码置 biz_id=NULL（红冲是会计行为，不是业务生成），
--     因此不会与原凭证撞键，也不会阻止原单据重生成
--
-- 前置检查（结果为 0 行才能继续）：
--   SELECT tenant_id, biz_type, biz_id, COUNT(*) c
--     FROM yc_fin_voucher WHERE biz_id IS NOT NULL AND status <> 3
--    GROUP BY tenant_id, biz_type, biz_id HAVING c > 1;
--   有重复先人工确认保留哪张，本脚本不会自动删数据。
--
-- 回滚：sql/rollback/U20261217110000__fin_voucher_biz_unique.rollback.sql
-- ============================================================

SET NAMES utf8mb4;

ALTER TABLE yc_fin_voucher
  ADD COLUMN active_biz_key VARCHAR(200)
    GENERATED ALWAYS AS (
      CASE
        WHEN status <> 3 AND biz_id IS NOT NULL AND biz_type IS NOT NULL
          THEN CONCAT(tenant_id, ':', biz_type, ':', biz_id)
        ELSE NULL
      END
    ) STORED COMMENT '仅有效凭证的业务键，用于防重复生成',
  ADD UNIQUE KEY uk_fin_voucher_active_biz (active_biz_key);
