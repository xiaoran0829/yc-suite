-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216060000__app_store.sql
-- ============================================================
-- V20261216060000：应用库（B1）
--
-- 定位：模块 = 应用。客户在「应用市场」自行装/卸，不用改代码。
--   INTERNAL 内置：装=启用菜单，卸=隐藏菜单（数据保留）
--   EXTERNAL 外部：有 entry_url，点进去跳转/iframe（如 safety）
--
-- 回滚：DROP TABLE yc_app_install; DROP TABLE yc_app;
--       DELETE FROM yc_sys_menu WHERE id IN (8100, 8101);
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_app (
  id            BIGINT NOT NULL AUTO_INCREMENT,
  app_key       VARCHAR(64)  NOT NULL COMMENT '唯一标识：contract/crm/erp/...',
  app_name      VARCHAR(100) NOT NULL COMMENT '应用名',
  app_desc      VARCHAR(500) NULL COMMENT '一句话描述',
  icon          VARCHAR(32)  NULL COMMENT '图标标识（前端 AppIcon 用）',
  color         VARCHAR(16)  NULL COMMENT '图标底色',
  category      VARCHAR(32)  NOT NULL DEFAULT 'office' COMMENT 'office 协同 / biz 业务 / ops 运维 / sys 系统',
  app_type      VARCHAR(16)  NOT NULL DEFAULT 'INTERNAL' COMMENT 'INTERNAL 内置 / EXTERNAL 外部',
  network       VARCHAR(16)  NOT NULL DEFAULT 'INTRANET' COMMENT 'INTRANET 内网 / INTERNET 外网',
  price         VARCHAR(16)  NOT NULL DEFAULT 'FREE' COMMENT 'FREE / PAID',
  version       VARCHAR(32)  NULL,
  author        VARCHAR(64)  NULL,
  entry_url     VARCHAR(255) NULL COMMENT '外部应用入口',
  menu_root_id  BIGINT       NULL COMMENT '关联的菜单根节点 id（装/卸时启用或隐藏）',
  perm_codes    VARCHAR(500) NULL COMMENT '关联权限点，逗号分隔',
  required      TINYINT      NOT NULL DEFAULT 0 COMMENT '1 必装不可卸',
  install_count INT          NOT NULL DEFAULT 0 COMMENT '安装数（展示）',
  view_count    INT          NOT NULL DEFAULT 0 COMMENT '浏览数（展示）',
  sort          INT          NOT NULL DEFAULT 0,
  status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 上架 0 下架',
  create_time   DATETIME     NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_app_key (app_key),
  KEY idx_category (category)
) COMMENT='应用注册表';

CREATE TABLE IF NOT EXISTS yc_app_install (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  tenant_id    BIGINT NOT NULL DEFAULT 0,
  app_key      VARCHAR(64) NOT NULL,
  version      VARCHAR(32) NULL,
  installed    TINYINT NOT NULL DEFAULT 1 COMMENT '1 已装 0 已卸',
  install_by   BIGINT NULL,
  install_time DATETIME NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_app (tenant_id, app_key)
) COMMENT='租户应用安装记录';

-- 预置：7 个已有模块（默认已装）
INSERT IGNORE INTO yc_app (app_key, app_name, app_desc, icon, color, category, app_type, version, author, menu_root_id, required, install_count, view_count, sort, status, create_time) VALUES
('oa',       '办公协同', '公告、待办、消息中心、站内信',           'notice',   '#4F46E5', 'office', 'INTERNAL', 'V1.1', '慧淞信息技术', 2000, 1, 128, 356, 10, 1, NOW()),
('wf',       '审批中心', '自研流程引擎，会签/或签/条件分支/退回',   'approve',  '#0EA5E9', 'office', 'INTERNAL', 'V1.1', '慧淞信息技术', 3000, 1, 128, 412, 20, 1, NOW()),
('contract', '合同管理', '台账、明细行、到期提醒、OCR 识别',        'contract', '#F59E0B', 'biz',    'INTERNAL', 'V1.1', '慧淞信息技术', 5000, 0, 96,  288, 30, 1, NOW()),
('crm',      '客户管理', '客户、商机、跟进、公海、行级权限',        'customer', '#10B981', 'biz',    'INTERNAL', 'V1.1', '慧淞信息技术', 4000, 0, 88,  240, 40, 1, NOW()),
('erp',      '进销存',   '物料、采购、销售、库存、流水追溯',        'material', '#EF4444', 'biz',    'INTERNAL', 'V1.1', '慧淞信息技术', 7000, 0, 72,  196, 50, 1, NOW()),
('mes',      '生产制造', '工单、报工、完工入库',                    'workorder','#8B5CF6', 'biz',    'INTERNAL', 'V1.1', '慧淞信息技术', 6000, 0, 64,  172, 60, 1, NOW()),
('fin',      '财务管理', '科目、凭证、账簿、出纳、报销、结算',      'money',    '#EC4899', 'biz',    'INTERNAL', 'V1.1', '慧淞信息技术', 8000, 0, 40,  120, 70, 1, NOW());

-- 预置：5 个待建模块（上架但未装，给客户看到路线图）
INSERT IGNORE INTO yc_app (app_key, app_name, app_desc, icon, color, category, app_type, version, author, required, install_count, view_count, sort, status, create_time) VALUES
('ticket',   '工单中心', '受理-分派-处理-关闭，支持免登录提单',     'ticket',  '#64748B', 'office', 'INTERNAL', 'V1.2', '慧淞信息技术', 0, 0, 96, 80, 1, NOW()),
('asset',    '资产管理', '资产台账、变更、巡检、设备账号、License', 'asset',   '#0D9488', 'ops',    'INTERNAL', 'V1.2', '慧淞信息技术', 0, 0, 84, 90, 1, NOW()),
('monitor',  '运维监控', '主机资源、端口、进程、接口探活、告警',     'monitor', '#F97316', 'ops',    'INTERNAL', 'V1.2', '慧淞信息技术', 0, 0, 76, 100, 1, NOW()),
('auditlog', '日志中心', '登录日志、异常日志、检索、告警、留存',     'log',     '#6366F1', 'ops',    'INTERNAL', 'V1.2', '慧淞信息技术', 0, 0, 68, 110, 1, NOW()),
('safety',   '安全员工时', '扫码计时、工时核定、结算导出',          'timer',   '#84CC16', 'biz',    'EXTERNAL', 'V1.0', '慧淞信息技术', 0, 0, 52, 120, 1, NOW());

-- 默认全部已装（7 个内置模块）
INSERT IGNORE INTO yc_app_install (tenant_id, app_key, version, installed, install_time)
SELECT 0, app_key, version, 1, NOW() FROM yc_app
WHERE status = 1 AND app_key IN ('oa','wf','contract','crm','erp','mes','fin');

-- 菜单入口
INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8100, 1000, '应用市场', 'apps', 'system/AppStore', 'sys:app:list', 'C', 1, 6),
  (8101, 8100, '应用安装', '',     NULL,              'sys:app:install', 'F', 1, 1);
