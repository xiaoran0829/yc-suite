-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216190000__oa_forum.sql
-- ============================================================
-- V20261216190000：内部论坛（B6-5 极简版）
--
-- 说明：相册不做（附件已支持图片预览，重复建设价值低）。
-- 论坛只做「发帖 + 回复 + 置顶」，不做板块/积分/审核流。
-- 回滚：DROP TABLE yc_forum_reply; DROP TABLE yc_forum;
--       DELETE FROM yc_sys_menu WHERE id BETWEEN 8320 AND 8323;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_forum (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  title       VARCHAR(200) NOT NULL,
  content     TEXT         NULL,
  author_id   BIGINT       NOT NULL,
  dept_id     BIGINT       NULL,
  top_flag    TINYINT      NOT NULL DEFAULT 0 COMMENT '1 置顶',
  reply_count INT          NOT NULL DEFAULT 0,
  view_count  INT          NOT NULL DEFAULT 0,
  last_reply_at DATETIME   NULL,
  tenant_id   BIGINT       NOT NULL DEFAULT 0,
  create_time DATETIME     NULL,
  del_flag    TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_top (tenant_id, top_flag, last_reply_at)
) COMMENT='论坛帖子';

CREATE TABLE IF NOT EXISTS yc_forum_reply (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  post_id     BIGINT NOT NULL,
  content     VARCHAR(2000) NOT NULL,
  author_id   BIGINT NOT NULL,
  create_time DATETIME NULL,
  del_flag    TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_post (post_id)
) COMMENT='论坛回复';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8320, 2000, '内部论坛', 'forum', 'oa/ForumList', 'oa:forum:list', 'C', 1, 13),
  (8321, 8320, '发帖',     '',      NULL,           'oa:forum:add',  'F', 1, 1),
  (8322, 8320, '回复',     '',      NULL,           'oa:forum:reply','F', 1, 2);
