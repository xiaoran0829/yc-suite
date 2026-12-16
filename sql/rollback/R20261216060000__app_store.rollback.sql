-- 回滚：V20261216060000__app_store
DELETE FROM yc_sys_menu WHERE id IN (8100, 8101);
DROP TABLE IF EXISTS yc_app_install;
DROP TABLE IF EXISTS yc_app;
