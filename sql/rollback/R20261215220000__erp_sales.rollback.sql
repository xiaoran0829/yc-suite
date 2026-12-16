-- 回滚：V20261215220000__erp_sales
DELETE FROM yc_sys_menu WHERE id IN (7112,7113,7114,7115);
DROP TABLE IF EXISTS yc_erp_sales_item;
DROP TABLE IF EXISTS yc_erp_sales;
