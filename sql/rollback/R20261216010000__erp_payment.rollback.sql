-- 回滚：V20261216010000__erp_payment
DELETE FROM yc_sys_menu WHERE id IN (7116, 7117);
DROP TABLE IF EXISTS yc_erp_payment;
