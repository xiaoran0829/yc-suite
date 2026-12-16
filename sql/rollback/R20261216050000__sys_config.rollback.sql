-- 回滚：V20261216050000__sys_config
--
-- 重要更正（2026-12-14，回滚演练发现）：
--   原脚本末尾 `ALTER TABLE yc_sys_config DROP INDEX uk_config_key;` 是错的。
--   uk_config_key 是**基线建表时自带**的唯一索引（见 yc_suite_schema.sql），
--   迁移里只是「若不存在则补建」，回滚无条件 DROP 会把基线索引删掉，
--   导致「迁移 → 回滚」后结构与基线不一致。
--   现更正为：只删数据与本迁移新增的列，不动基线索引。

DELETE FROM yc_sys_config WHERE config_key IN (
 'site.name','site.short_name','site.logo','site.favicon','site.copyright','site.icp',
 'theme.primary','theme.mode','theme.radius','theme.sidebar_width','theme.font_size',
 'login.title','login.subtitle','login.bg','login.notice',
 'upload.max_size_mb','upload.allow_ext',
 'mail.enabled','mail.host','mail.port','mail.username','mail.password','mail.from');

DELETE FROM yc_sys_menu WHERE id = 6202;

-- 仅当存在本迁移新增的列时才删除（老库结构可能没有这些列）
SET @db := DATABASE();
SET @has_sort := (SELECT COUNT(*) FROM information_schema.columns
                   WHERE table_schema=@db AND table_name='yc_sys_config' AND column_name='sort');
SET @sql := IF(@has_sort > 0,
  'ALTER TABLE yc_sys_config DROP COLUMN sort, DROP COLUMN is_public, DROP COLUMN config_group',
  'SELECT ''yc_sys_config 无 sort 列，跳过 DROP COLUMN'' AS note');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;
