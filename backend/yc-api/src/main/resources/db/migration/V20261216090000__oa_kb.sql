-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216090000__oa_kb.sql
-- ============================================================
-- V20261216090000：知识库（B2 政企刚需之三）
--
-- 功能：分类（树）、文档（富文本/Markdown 文本）、附件、版本、检索、权限（公开/部门/私有）
-- 回滚：DROP TABLE yc_kb_doc; DROP TABLE yc_kb_category;
--       DELETE FROM yc_sys_menu WHERE id BETWEEN 8220 AND 8225;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_kb_category (
  id         BIGINT NOT NULL AUTO_INCREMENT,
  parent_id  BIGINT NOT NULL DEFAULT 0,
  cat_name   VARCHAR(64) NOT NULL,
  cat_desc   VARCHAR(255) NULL,
  sort       INT NOT NULL DEFAULT 0,
  tenant_id  BIGINT NOT NULL DEFAULT 0,
  create_time DATETIME NULL,
  PRIMARY KEY (id),
  KEY idx_parent (parent_id)
) COMMENT='知识库分类';

CREATE TABLE IF NOT EXISTS yc_kb_doc (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  category_id BIGINT NOT NULL,
  title       VARCHAR(200) NOT NULL,
  content     LONGTEXT NULL COMMENT '正文（Markdown/纯文本）',
  summary     VARCHAR(500) NULL COMMENT '摘要',
  tags        VARCHAR(255) NULL COMMENT '标签，逗号分隔',
  /** PUBLIC 全员 / DEPT 本部门 / PRIVATE 仅自己 */
  scope       VARCHAR(16) NOT NULL DEFAULT 'PUBLIC',
  dept_id     BIGINT NULL,
  version     INT NOT NULL DEFAULT 1,
  view_count  INT NOT NULL DEFAULT 0,
  author_id   BIGINT NOT NULL,
  status      TINYINT NOT NULL DEFAULT 1 COMMENT '1 正常 0 归档',
  tenant_id   BIGINT NOT NULL DEFAULT 0,
  create_time DATETIME NULL,
  update_time DATETIME NULL,
  del_flag    TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_cat (category_id),
  KEY idx_author (author_id),
  FULLTEXT KEY ft_title_summary (title, summary)
) COMMENT='知识库文档';

INSERT IGNORE INTO yc_kb_category (id, parent_id, cat_name, cat_desc, sort, tenant_id, create_time) VALUES
(1, 0, '制度流程', '公司制度、管理办法、操作规范', 10, 0, NOW()),
(2, 0, '技术文档', '技术方案、部署手册、故障处理', 20, 0, NOW()),
(3, 0, '常见问题', '客户与内部常问的问题及标准答复', 30, 0, NOW()),
(4, 0, '培训资料', '新人培训、岗位技能、案例复盘', 40, 0, NOW());

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8220, 2000, '知识库',   'kb',      'oa/KbList',     'oa:kb:list',  'C', 1, 5),
  (8221, 8220, '新建文档', '',        NULL,            'oa:kb:add',   'F', 1, 1),
  (8222, 8220, '编辑文档', '',        NULL,            'oa:kb:edit',  'F', 1, 2),
  (8223, 8220, '删除文档', '',        NULL,            'oa:kb:del',   'F', 1, 3),
  (8224, 8220, '分类管理', '',        NULL,            'oa:kb:cat',   'F', 1, 4);
