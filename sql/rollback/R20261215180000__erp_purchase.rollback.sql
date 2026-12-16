-- 回滚：V20261215180000__erp_purchase
DELETE FROM yc_sys_menu WHERE id IN (7107,7108,7109,7110);
DELETE FROM yc_erp_supplier WHERE supplier_no = 'S-001';
