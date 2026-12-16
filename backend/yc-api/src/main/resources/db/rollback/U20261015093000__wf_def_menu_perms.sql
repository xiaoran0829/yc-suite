-- 回滚脚本（手工执行，Flyway 社区版不自动执行 R 脚本）
-- 对应迁移：V20261015093000__wf_def_menu_perms.sql
-- 库：yc_suite（执行时请连到该库）
-- 说明：删除本迁移新增的菜单与按钮权限行（共 3 行，id 3400/3401/3402）。
--       只删本迁移 INSERT 的 id，不动其它菜单、不 DROP / 不 ALTER。
-- ⚠️ 若已有角色通过 role_menu 绑定了 3400/3401/3402，需一并清理（本脚本不含 role_menu，按需手工）。

SET NAMES utf8mb4;

DELETE FROM yc_sys_menu WHERE id IN (3400, 3401, 3402);
