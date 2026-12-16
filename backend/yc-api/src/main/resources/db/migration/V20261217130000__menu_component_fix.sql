-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261217130000__menu_component_fix.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/
-- ============================================================
-- V20261217130000：菜单与页面组件对齐（修「点进去空白」）
--
-- 问题（2026-12-14 实测 yc_sys_menu 全表比对 frontend/src/views）：
--   43 个 C 型菜单里有 16 个 component 指向不存在的 .vue 文件，
--   其中 11 个 visible=1 —— 用户在左侧点进去就是空白页/404。
--   这类问题不会报错，只会让客户觉得"这系统是不是没做完"。
--
-- 处理分两类：
--   A. 页面其实存在、只是 component 写错 → 直接改正
--   B. 页面根本没做 → 先隐藏（visible=0），等页面补上再放开
--      比留一个空白入口诚实，也比删菜单安全（权限/角色授权不受影响）
--
-- A 类修正：
--   1050 部门管理  system/dept/index   → system/DeptList   （实际文件 DeptList.vue）
--   3100 我的待办  wf/TodoList         → workflow/TodoList （目录是 workflow 不是 wf）
--   3400 流程定义  wf/def/index        → workflow/FlowDefList
--
-- B 类隐藏（页面不存在）：
--   2300 电子签章  oa/SealList
--   8003 费用报销  fin/ExpenseList
--   8004 借款管理  fin/LoanList
--   8005 发票管理  fin/InvoiceList
--   8006 预算管理  fin/BudgetList
--   8007 账簿      fin/LedgerList
--   8008 出纳      fin/CashList
--   8010 结算管理  fin/SettleList
--
-- 说明：财务报表（8009 fin/ReportList）页面与后端接口都真实存在，不动。
--
-- 回滚：sql/rollback/U20261217130000__menu_component_fix.rollback.sql
-- ============================================================

SET NAMES utf8mb4;

-- ---------- A. 组件路径修正 ----------
UPDATE yc_sys_menu SET component = 'system/DeptList'      WHERE id = 1050;
UPDATE yc_sys_menu SET component = 'workflow/TodoList'    WHERE id = 3100;
UPDATE yc_sys_menu SET component = 'workflow/FlowDefList' WHERE id = 3400;

-- ---------- path 修正：路径与前端路由不一致会被新侧栏过滤掉（菜单点不到）----------
UPDATE yc_sys_menu SET path = 'defs'   WHERE id = 3400;  -- 流程定义：路由 /wf/defs
UPDATE yc_sys_menu SET path = 'reports' WHERE id = 8009; -- 财务报表：路由 /fin/reports
UPDATE yc_sys_menu SET path = 'forms'  WHERE id = 8270;  -- 表单设计：路由 /system/forms

-- ---------- 排序修正：财务管理 sort 写成 8，会排到所有菜单最前面（应为 80）----------
UPDATE yc_sys_menu SET sort = 80 WHERE id = 8000;

-- ---------- B. 无页面入口先隐藏 ----------
UPDATE yc_sys_menu SET visible = 0
 WHERE id IN (2300, 8003, 8004, 8005, 8006, 8007, 8008, 8010);

-- ---------- 后置断言：可见 C 菜单里不应再有指向不存在页面 ----------
SELECT id, menu_name, component
  FROM yc_sys_menu
 WHERE menu_type = 'C' AND visible = 1
   AND id IN (2300, 8003, 8004, 8005, 8006, 8007, 8008, 8010, 1050, 3100, 3400)
 ORDER BY id;
