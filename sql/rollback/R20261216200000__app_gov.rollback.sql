-- 回滚：V20261216200000__app_gov
DELETE FROM yc_app_install WHERE app_key = 'gov';
DELETE FROM yc_app WHERE app_key = 'gov';
