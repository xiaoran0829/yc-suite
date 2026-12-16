-- 回滚：V20261216120000__oa_supervise
DELETE FROM yc_sys_menu WHERE id BETWEEN 8250 AND 8256;
DROP TABLE IF EXISTS yc_supervise_log;
DROP TABLE IF EXISTS yc_supervise;
