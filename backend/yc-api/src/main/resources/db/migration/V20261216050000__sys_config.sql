-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216050000__sys_config.sql
-- ============================================================
-- V20261216050000：系统配置扩充（个性化设置）
-- 依据：系统基本设置 / 登录页设置 / 主题设置
--
-- 说明：
--   1. 列与索引用动态 SQL 判断，已存在则跳过（可重复执行）
--   2. 配置项逐条 INSERT IGNORE（批量 VALUES 在本环境会失败）
--
-- 回滚：见 code/sql/rollback/R20261216050000__sys_config.rollback.sql
-- ============================================================

SET NAMES utf8mb4;

-- 1. 补列（已存在则跳过）
SET @db := DATABASE();

SET @s := (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE yc_sys_config ADD COLUMN config_group VARCHAR(32) NOT NULL DEFAULT ''site'' COMMENT ''分组''',
  'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = @db AND table_name = 'yc_sys_config' AND column_name = 'config_group');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE yc_sys_config ADD COLUMN is_public TINYINT NOT NULL DEFAULT 1 COMMENT ''1 前端可读''',
  'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = @db AND table_name = 'yc_sys_config' AND column_name = 'is_public');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @s := (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE yc_sys_config ADD COLUMN sort INT NOT NULL DEFAULT 0',
  'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = @db AND table_name = 'yc_sys_config' AND column_name = 'sort');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 2. 唯一索引（已存在则跳过）
SET @s := (SELECT IF(COUNT(*) = 0,
  'ALTER TABLE yc_sys_config ADD UNIQUE KEY uk_config_key (config_key)',
  'SELECT 1')
  FROM information_schema.statistics
  WHERE table_schema = @db AND table_name = 'yc_sys_config' AND index_name = 'uk_config_key');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- 3. 预置配置项（逐条，幂等）
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('site.name','慧淞协同','企业名称（显示在顶栏与浏览器标题）','site',1,10);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('site.short_name','YCS','企业简称（Logo 旁小字）','site',1,20);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('site.logo','','Logo 图片地址（留空用默认）','site',1,30);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('site.favicon','','浏览器图标地址','site',1,40);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('site.copyright','慧淞信息技术','页脚版权单位','site',1,50);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('site.icp','渝ICP备2026024738号','备案号','site',1,60);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('theme.primary','#4F46E5','主题主色（十六进制）','theme',1,10);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('theme.mode','light','默认配色：light/dark','theme',1,20);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('theme.radius','12','卡片圆角（px）','theme',1,30);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('theme.sidebar_width','224','侧栏展开宽度（px）','theme',1,40);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('theme.font_size','14','正文字号（px）','theme',1,50);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('login.title','慧淞协同办公平台','登录页主标题','login',1,10);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('login.subtitle','统一协同 · 流程驱动 · 数据本地','登录页副标题','login',1,20);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('login.bg','','登录页背景图地址（留空用默认渐变）','login',1,30);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('login.notice','','登录页公告（内部使用提示等）','login',1,40);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('upload.max_size_mb','50','单个附件上限（MB）','upload',1,10);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('upload.allow_ext','jpg,jpeg,png,gif,pdf,doc,docx,xls,xlsx,ppt,pptx,zip,rar','允许上传的扩展名','upload',1,20);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('mail.enabled','false','是否启用邮件通知','mail',1,10);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('mail.host','','SMTP 服务器','mail',0,20);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('mail.port','465','SMTP 端口','mail',0,30);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('mail.username','','SMTP 账号','mail',0,40);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('mail.password','','SMTP 密码（接口返回时打码）','mail',0,50);
INSERT IGNORE INTO yc_sys_config (config_key, config_value, remark, config_group, is_public, sort) VALUES ('mail.from','','发件人地址','mail',0,60);

-- 4. 菜单入口（幂等）
INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (6202, 1000, '系统设置', 'settings', 'system/Settings', 'sys:config:list', 'C', 1, 5);
