-- ============================================================
-- 回滚 U20261217140000：撤销预设角色与菜单绑定
-- 只删本迁移新增的 6 个角色及其绑定；销售主管恢复为「未绑定」状态（原状态）。
-- ============================================================
USE yc_suite;

SET NAMES utf8mb4;

DELETE rm FROM yc_sys_role_menu rm
JOIN yc_sys_role r ON r.id = rm.role_id
WHERE r.role_key IN ('dept_manager','finance','hr_admin','warehouse','production','staff','crm_sales_lead');

DELETE FROM yc_sys_role
WHERE role_key IN ('dept_manager','finance','hr_admin','warehouse','production','staff');
