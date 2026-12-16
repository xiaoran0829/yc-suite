-- 回滚：V20261215160000__erp_stock
DELETE FROM yc_sys_menu WHERE id IN (7104, 7105);
DELETE FROM yc_erp_warehouse WHERE wh_code = 'WH01';
