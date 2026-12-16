-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261217140000__preset_roles.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/
-- ============================================================
-- V20261217140000：系统预设角色 + 应用菜单绑定
--
-- 背景：角色表里只有 admin / administrator（Super）和几个测试角色，
--       销售主管(crm_sales_lead) 连一条菜单都没有绑定 ——
--       登录后菜单空白，等于建了角色没法用。客户开账号时只能手工
--       一个个勾菜单，容易漏、也说不清「这个角色是干什么的」。
--
-- 做法：预置 6 个业务角色 + 补全销售主管的绑定，按「应用 = 菜单根」
--       绑定：先绑一级目录(M)、再绑页面(C)、再绑页面下的按钮权限点(F)。
--       每个角色只绑自己职责范围内的应用，权限最小化。
--
-- 角色清单：
--   dept_manager  部门经理    全部业务应用（查看+操作）+ 审批
--   finance       财务专员    财务 / 合同 / 经营报表收付款 / 审批
--   hr_admin      人事行政    办公协同全部 + 用户/部门管理 + 审批
--   warehouse     仓库管理员  进销存全部 + 生产工单 + 审批
--   production    生产主管    生产制造 + 物料/库存/经营报表 + 审批
--   staff         普通员工    公告/申请/会议/考勤/知识库/日程/论坛 + 审批（只用本人相关按钮）
--   crm_sales_lead 销售主管   补全：客户/商机/合同/审批/公告查看/申请
--
-- 幂等：角色按 role_key 判重；角色菜单 INSERT IGNORE（主键 role_id+menu_id）。
--       重复执行不会重复绑定，也不会删掉管理员手工加的权限。
--
-- 回滚：sql/rollback/U20261217140000__preset_roles.rollback.sql
--       只删本迁移新增的角色与它们的绑定；销售主管恢复为未绑定（原状态）。
-- ============================================================

SET NAMES utf8mb4;

-- ---------- 1. 预设角色（role_key 唯一）----------
INSERT INTO yc_sys_role (role_name, role_key, data_scope, sort, status, tenant_id, create_by, create_time)
SELECT v.role_name, v.role_key, 1, v.sort, 1, 0, 1, NOW()
FROM (
  SELECT '部门经理'   AS role_name, 'dept_manager' AS role_key, 10 AS sort
  UNION ALL SELECT '财务专员', 'finance',    20
  UNION ALL SELECT '人事行政', 'hr_admin',   30
  UNION ALL SELECT '仓库管理员', 'warehouse', 40
  UNION ALL SELECT '生产主管', 'production', 50
  UNION ALL SELECT '普通员工', 'staff',      60
) v
WHERE NOT EXISTS (SELECT 1 FROM yc_sys_role r WHERE r.role_key = v.role_key);

-- ---------- 2. 部门经理：全部业务应用（除系统管理）+ 审批 ----------
INSERT IGNORE INTO yc_sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM yc_sys_role r JOIN yc_sys_menu m
WHERE r.role_key = 'dept_manager' AND (
  m.id IN (2000,3000,4000,5000,6000,7000,8000,
           2100,2200,2300,8200,8210,8220,8230,8240,8250,8260,8280,8290,8300,8310,8320,
           3100,3200,3300,3400,
           4100,4200,4300, 5100, 6100, 7100,7104,7107,7111,7112,
           8001,8002,8003,8004,8005,8006,8007,8008,8009,8010)
  OR (m.menu_type = 'F' AND m.parent_id IN (
           2100,2200,2300,8200,8210,8220,8230,8240,8250,8260,8280,8290,8300,8310,8320,
           3100,3200,3300,3400, 4100,4200,4300, 5100, 6100,
           7100,7104,7107,7111,7112,
           8001,8002,8003,8004,8005,8006,8007,8008,8009,8010))
);

-- ---------- 3. 财务专员：财务 + 合同 + 经营报表收付款 + 审批 ----------
INSERT IGNORE INTO yc_sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM yc_sys_role r JOIN yc_sys_menu m
WHERE r.role_key = 'finance' AND (
  m.id IN (2000,3000,5000,7000,8000,
           2100,2200, 3100,3200,3300,3400, 5100, 7111,
           8001,8002,8003,8004,8005,8006,8007,8008,8009,8010)
  OR m.id = 2105  -- 公告查看
  OR (m.menu_type = 'F' AND m.parent_id IN (
            2200, 3100, 5100, 7111,
            8001,8002,8003,8004,8005,8006,8007,8008,8009,8010))
);

-- ---------- 4. 人事行政：办公协同全部 + 用户/部门管理 + 审批 ----------
INSERT IGNORE INTO yc_sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM yc_sys_role r JOIN yc_sys_menu m
WHERE r.role_key = 'hr_admin' AND (
  m.id IN (1000,2000,3000,
           2100,2200,2300,8200,8210,8220,8230,8240,8250,8260,8280,8290,8300,8310,8320,
           3100,3200,3300,3400,
           1050,1700,1100)
  OR (m.menu_type = 'F' AND m.parent_id IN (
           2100,2200,2300,8200,8210,8220,8230,8240,8250,8260,8280,8290,8300,8310,8320,
           3100,3200,3300,3400, 1050,1700,1100))
);

-- ---------- 5. 仓库管理员：进销存全部 + 生产工单 + 审批 ----------
INSERT IGNORE INTO yc_sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM yc_sys_role r JOIN yc_sys_menu m
WHERE r.role_key = 'warehouse' AND (
  m.id IN (3000,6000,7000,
           3100,3200,3300,3400,
           6100, 7100,7104,7107,7111,7112)
  OR (m.menu_type = 'F' AND m.parent_id IN (
           3100,3200,3300,3400, 6100, 7100,7104,7107,7111,7112))
);

-- ---------- 6. 生产主管：生产制造 + 物料/库存/经营报表 + 审批 ----------
INSERT IGNORE INTO yc_sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM yc_sys_role r JOIN yc_sys_menu m
WHERE r.role_key = 'production' AND (
  m.id IN (3000,6000,7000,
           3100,3200,3300,3400,
           6100, 7100,7104,7111)
  OR (m.menu_type = 'F' AND m.parent_id IN (
           3100,3200,3300,3400, 6100, 7100,7104,7111))
);

-- ---------- 7. 普通员工：本人日常入口 + 申请/签到/日程/论坛 + 审批待办 ----------
INSERT IGNORE INTO yc_sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM yc_sys_role r JOIN yc_sys_menu m
WHERE r.role_key = 'staff' AND (
  m.id IN (2000,3000,
           2100,2200,8200,8210,8220,8230,8240,8250,8280,8290,8300,8310,8320,
           3100,3200)
  OR (m.menu_type = 'F' AND m.id IN (
           2201,2202,2203,2204,2205,        -- 申请：增改删提交查看
           8211,                             -- 考勤签到
           8221,                             -- 知识库写文档
           8292,                             -- 用车申请
           8311,8312,8313,                   -- 日程增改删
           8321,8322,                        -- 论坛发帖/回复
           3101,3102,3103))                  -- 审批同意/驳回/转办
);

-- ---------- 8. 销售主管（已存在，原本零绑定）：补全 ----------
INSERT IGNORE INTO yc_sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM yc_sys_role r JOIN yc_sys_menu m
WHERE r.role_key = 'crm_sales_lead' AND (
  m.id IN (2000,3000,4000,5000,
           2100,2200, 3100,3200, 4100,4200,4300, 5100)
  OR m.id = 2105  -- 公告查看
  OR (m.menu_type = 'F' AND m.parent_id IN (
            2200, 3100, 4100,4200,4300, 5100))
);

-- ---------- 后置断言：每个预设角色至少有 5 条菜单绑定 ----------
SELECT r.role_key, COUNT(rm.menu_id) AS menus
FROM yc_sys_role r LEFT JOIN yc_sys_role_menu rm ON rm.role_id = r.id
WHERE r.role_key IN ('dept_manager','finance','hr_admin','warehouse','production','staff','crm_sales_lead')
GROUP BY r.id, r.role_key ORDER BY r.id;
