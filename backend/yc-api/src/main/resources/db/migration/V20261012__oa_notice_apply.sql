-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261012__oa_notice_apply.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/
-- ============================================================
-- 迁移脚本 V20261012：OA 公告通知 + 申请单（审批中心载体）
-- 库：yc_suite  引擎：InnoDB  字符集：utf8mb4
-- 说明：M1 基线（sql/yc_suite_schema.sql）冻结不含 OA 表，M2 新增走本文件。
--       执行账号需有 DDL 权限（应用账号 yc_app 无 DDL，须由运维用建库账号执行）。
-- 修订：首版字典 INSERT 误带基线不存在的列（dict_type.remark / dict_data.status），
--       已对齐基线真实列结构（dict_type: dict_name,dict_type；dict_data: ...,sort）。
-- 回滚：DROP TABLE IF EXISTS yc_oa_notice_read, yc_oa_notice, yc_oa_apply;
--       DELETE FROM yc_sys_dict_data WHERE dict_type IN ('oa_apply_biz_type','oa_notice_type');
--       DELETE FROM yc_sys_dict_type WHERE dict_type IN ('oa_apply_biz_type','oa_notice_type');
-- ============================================================

SET NAMES utf8mb4;

-- ---------- OA：公告通知 ----------

CREATE TABLE yc_oa_notice (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  title        VARCHAR(200) NOT NULL,
  content      TEXT NULL,
  notice_type  TINYINT NOT NULL DEFAULT 1 COMMENT '1通知 2公告',
  dept_scope   VARCHAR(500) NULL COMMENT '发布范围部门ID，逗号分隔，空=全员',
  status       TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1已发布 2已撤回',
  publish_by   BIGINT NULL,
  publish_time DATETIME NULL,
  tenant_id    BIGINT NOT NULL DEFAULT 0,
  create_by BIGINT NULL, create_time DATETIME NULL,
  update_by BIGINT NULL, update_time DATETIME NULL,
  del_flag  TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_status_publish (status, publish_time)
) COMMENT='OA公告';

CREATE TABLE yc_oa_notice_read (
  id        BIGINT NOT NULL AUTO_INCREMENT,
  notice_id BIGINT NOT NULL,
  user_id   BIGINT NOT NULL,
  read_time DATETIME NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_notice_user (notice_id, user_id)
) COMMENT='OA公告已读记录';

-- ---------- OA：申请单（请假/报销/用章/采购统一载体） ----------

CREATE TABLE yc_oa_apply (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  apply_no     VARCHAR(64) NOT NULL,
  biz_type     VARCHAR(32) NOT NULL COMMENT 'leave/expense/seal/purchase',
  title        VARCHAR(200) NOT NULL,
  form_json    TEXT NULL COMMENT '表单内容JSON，结构随 biz_type',
  applicant_id BIGINT NULL,
  dept_id      BIGINT NULL,
  status       TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1审批中 2已通过 3已驳回 4已撤销',
  instance_id  BIGINT NULL COMMENT '关联 yc_wf_instance.id',
  apply_time   DATETIME NULL,
  tenant_id    BIGINT NOT NULL DEFAULT 0,
  create_by BIGINT NULL, create_time DATETIME NULL,
  update_by BIGINT NULL, update_time DATETIME NULL,
  del_flag  TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_apply_no (apply_no),
  KEY idx_applicant (applicant_id),
  KEY idx_status (status),
  KEY idx_instance (instance_id)
) COMMENT='OA申请单';

-- ---------- 字典：审批类型 / 公告类型 ----------

INSERT INTO yc_sys_dict_type (dict_name, dict_type)
VALUES ('审批类型', 'oa_apply_biz_type'),
       ('公告类型', 'oa_notice_type');

INSERT INTO yc_sys_dict_data (dict_type, dict_label, dict_value, sort)
VALUES ('oa_apply_biz_type', '请假', 'leave', 1),
       ('oa_apply_biz_type', '报销', 'expense', 2),
       ('oa_apply_biz_type', '用章', 'seal', 3),
       ('oa_apply_biz_type', '采购', 'purchase', 4),
       ('oa_notice_type', '通知', '1', 1),
       ('oa_notice_type', '公告', '2', 2);
