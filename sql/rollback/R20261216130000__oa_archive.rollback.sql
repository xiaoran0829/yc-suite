-- 回滚：V20261216130000__oa_archive
DELETE FROM yc_sys_menu WHERE id BETWEEN 8260 AND 8266;
DROP TABLE IF EXISTS yc_archive_borrow;
DROP TABLE IF EXISTS yc_archive_item;
DROP TABLE IF EXISTS yc_archive;
