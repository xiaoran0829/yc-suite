-- ============================================================
-- 迁移脚本 V20261007200000：OA 电子签章（演示级）
-- 库：yc_suite  引擎：InnoDB  字符集：utf8mb4
-- 说明：L2 电子签章演示闭环所需的最小结构 —— 仅新增一张 oa_seal 表，
--       并补齐菜单 / 权限种子行（id 段 2300，挂在「办公协同」2000 下，
--       perms 与 mod-oa SealController 的 @PreAuthorize 逐一对齐）。
--       本迁移只新增对象：无 DROP、无 ALTER、不动任何历史迁移与存量数据，
--       可安全回滚（见文末回滚文件）。
--       执行账号需 DDL 权限（应用账号 yc_app 无 DDL，须由运维用建库账号执行）。
-- 回滚：db/migration/rollback/R20261007200000__oa_seal.rollback.sql
-- ============================================================

SET NAMES utf8mb4;

-- ---------- 新增：电子签章记录 ----------
-- 演示级：记录「发起签章 → 签署 → 按 sha256 验签」的最小字段。
CREATE TABLE IF NOT EXISTS oa_seal (
  id                     BIGINT NOT NULL AUTO_INCREMENT,
  biz_no                 VARCHAR(64) NOT NULL COMMENT '业务单号',
  contract_attachment_id BIGINT NULL COMMENT '合同附件ID => yc_sys_attachment.id',
  initiator_id           BIGINT NULL COMMENT '发起人用户ID',
  signer                 VARCHAR(64) NULL COMMENT '签署方（名称或用户标识）',
  status                 TINYINT NOT NULL DEFAULT 0 COMMENT '0待签署 1已签署',
  seal_sha256            VARCHAR(64) NULL COMMENT '签章文件 sha256 摘要（验签基准）',
  sign_time              DATETIME NULL COMMENT '签署时间戳',
  tenant_id              BIGINT NOT NULL DEFAULT 0,
  create_by BIGINT NULL, create_time DATETIME NULL,
  update_by BIGINT NULL, update_time DATETIME NULL,
  del_flag  TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_biz_no (biz_no),
  KEY idx_contract_attachment (contract_attachment_id),
  KEY idx_status (status)
) COMMENT='OA电子签章（演示级）';

-- ---------- 菜单 / 权限种子 ----------
-- 行格式对齐 V20261005190000__sys_menu_perms_seed.sql；
-- id 段 2300 为本迁移新增，不与既有 2xxx（2000~2205）冲突。
INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (2300, 2000, '电子签章', 'seal', 'oa/SealList', 'oa:seal:list', 'C', 1, 30),
  (2301, 2300, '发起签章', NULL, NULL, 'oa:seal:add', 'F', 1, 1),
  (2302, 2300, '签署', NULL, NULL, 'oa:seal:sign', 'F', 1, 2),
  (2303, 2300, '签章查询', NULL, NULL, 'oa:seal:query', 'F', 1, 3),
  (2304, 2300, '验签', NULL, NULL, 'oa:seal:verify', 'F', 1, 4);
