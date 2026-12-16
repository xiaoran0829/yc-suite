-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216140000__form_designer.sql
-- ============================================================
-- V20261216140000：表单设计器（B4 低代码核心）
--
-- 定位：客户自己拖字段生成单据，不找我们写代码。
-- 表：yc_form_def（表单定义，字段 schema 为 JSON）
--     yc_form_data（表单数据，按 schema 存 JSON）
-- 字段类型：TEXT/TEXTAREA/NUMBER/DATE/DATETIME/SELECT/RADIO/CHECKBOX/USER/DEPT/UPLOAD
-- 回滚：DROP TABLE yc_form_data; DROP TABLE yc_form_def;
--       DELETE FROM yc_sys_menu WHERE id BETWEEN 8270 AND 8276;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_form_def (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  form_key    VARCHAR(64)  NOT NULL COMMENT '表单标识，如 leave_apply',
  form_name   VARCHAR(100) NOT NULL COMMENT '表单名称',
  form_desc   VARCHAR(500) NULL,
  schema_json LONGTEXT     NOT NULL COMMENT '字段定义 JSON',
  layout      VARCHAR(16)  NOT NULL DEFAULT 'GRID' COMMENT 'GRID 栅格 / FLOW 流式',
  version     INT          NOT NULL DEFAULT 1,
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
  tenant_id   BIGINT       NOT NULL DEFAULT 0,
  create_by   BIGINT       NULL,
  create_time DATETIME     NULL,
  update_time DATETIME     NULL,
  del_flag    TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_form_key (tenant_id, form_key),
  KEY idx_status (status)
) COMMENT='表单定义';

CREATE TABLE IF NOT EXISTS yc_form_data (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  form_key    VARCHAR(64) NOT NULL,
  form_version INT        NOT NULL DEFAULT 1 COMMENT '提交时的表单版本',
  data_json   LONGTEXT    NOT NULL COMMENT '表单数据 JSON',
  biz_no      VARCHAR(64) NULL COMMENT '业务单号，可空',
  creator_id  BIGINT      NOT NULL,
  dept_id     BIGINT      NULL,
  status      TINYINT     NOT NULL DEFAULT 0 COMMENT '0 草稿 1 已提交 2 已完结',
  tenant_id   BIGINT      NOT NULL DEFAULT 0,
  create_time DATETIME    NULL,
  update_time DATETIME    NULL,
  del_flag    TINYINT     NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_form (form_key),
  KEY idx_creator (creator_id)
) COMMENT='表单数据';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8270, 1000, '表单设计', 'form',     'system/FormList',     'sys:form:list',  'C', 1, 7),
  (8271, 8270, '新建表单', '',         NULL,                  'sys:form:add',   'F', 1, 1),
  (8272, 8270, '编辑',     '',         NULL,                  'sys:form:edit',  'F', 1, 2),
  (8273, 8270, '删除',     '',         NULL,                  'sys:form:del',   'F', 1, 3),
  (8274, 8270, '填单',     '',         NULL,                  'sys:form:fill',  'F', 1, 4);

-- 预置一个示例表单：请假申请（演示字段设计器能力）
INSERT IGNORE INTO yc_form_def (form_key, form_name, form_desc, schema_json, layout, version, status, tenant_id, create_time) VALUES
('leave_demo', '请假申请（示例）', '演示表单设计器：拖字段、存 schema、动态渲染',
'{"fields":[{"key":"leaveType","label":"请假类型","type":"SELECT","required":true,"options":["事假","病假","年假","调休"],"span":12},{"key":"days","label":"请假天数","type":"NUMBER","required":true,"precision":1,"span":12},{"key":"startDate","label":"开始日期","type":"DATE","required":true,"span":12},{"key":"endDate","label":"结束日期","type":"DATE","required":true,"span":12},{"key":"reason","label":"请假事由","type":"TEXTAREA","required":true,"rows":4,"span":24}]}',
'GRID', 1, 1, 0, NOW());
