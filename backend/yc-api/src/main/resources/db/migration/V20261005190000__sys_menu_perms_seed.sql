-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261005190000__sys_menu_perms_seed.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/
-- ============================================================
-- 迁移脚本 V20261005190000：权限中心基础数据（菜单 / 权限标识）
-- 库：yc_suite
-- 说明：P02/P03 把 hasPermi 由 stub 换真后，登录用户的权限来自「角色 → 菜单 perms」。
--       本迁移补基础菜单树：目录(M) → 菜单(C) → 按钮(F)，perms 与代码中
--       @PreAuthorize("@ss.hasPermi('...')") 逐个对齐（共 41 个权限串，一一有出处）。
--       只写系统权限数据，不含业务示例数据；超管(role_key=admin)走角色直通，不需要 role_menu 记录。
--       固定 id 段：1xxx 平台 / 2xxx 办公 / 3xxx 工作流 / 4xxx 客户 / 5xxx 合同，便于回滚与后续引用。
-- 回滚：code/sql/rollback/U20261005190000__sys_menu_perms_seed.sql（按 id 段删除，仅删本迁移写入的行）
-- ============================================================

SET NAMES utf8mb4;

-- ---------- 平台域 ----------
INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (1000, 0, '系统管理', '/system', NULL, NULL, 'M', 1, 90),
  (1100, 1000, '用户管理', 'user', 'system/user/index', 'sys:user:list', 'C', 1, 10),
  (1101, 1100, '用户新增', NULL, NULL, 'sys:user:add', 'F', 1, 1),
  (1102, 1100, '用户修改', NULL, NULL, 'sys:user:edit', 'F', 1, 2),
  (1103, 1100, '用户删除', NULL, NULL, 'sys:user:remove', 'F', 1, 3),
  (1104, 1100, '重置密码', NULL, NULL, 'sys:user:resetPwd', 'F', 1, 4),
  (1200, 1000, '角色管理', 'role', 'system/role/index', 'sys:role:list', 'C', 1, 20),
  (1201, 1200, '角色新增', NULL, NULL, 'sys:role:add', 'F', 1, 1),
  (1202, 1200, '角色修改', NULL, NULL, 'sys:role:edit', 'F', 1, 2),
  (1203, 1200, '角色删除', NULL, NULL, 'sys:role:remove', 'F', 1, 3),
  (1300, 1000, '菜单管理', 'menu', 'system/menu/index', 'sys:menu:list', 'C', 1, 30),
  (1301, 1300, '菜单新增', NULL, NULL, 'sys:menu:add', 'F', 1, 1),
  (1302, 1300, '菜单修改', NULL, NULL, 'sys:menu:edit', 'F', 1, 2),
  (1303, 1300, '菜单删除', NULL, NULL, 'sys:menu:remove', 'F', 1, 3),
  (1400, 1000, '字典管理', 'dict', 'system/dict/index', 'sys:dict:list', 'C', 1, 40),
  (1401, 1400, '字典维护', NULL, NULL, 'sys:dict:edit', 'F', 1, 1),
  (1500, 1000, '参数设置', 'config', 'system/config/index', 'sys:config:list', 'C', 1, 50),
  (1501, 1500, '参数维护', NULL, NULL, 'sys:config:edit', 'F', 1, 1),
  (1600, 1000, '操作日志', 'log', 'system/log/index', 'sys:log:list', 'C', 1, 60),
  (1601, 1600, '日志清理', NULL, NULL, 'sys:log:remove', 'F', 1, 1);

-- ---------- 办公域（OA） ----------
INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (2000, 0, '办公协同', '/oa', NULL, NULL, 'M', 1, 20),
  (2100, 2000, '公告通知', 'notice', 'oa/notice/index', 'oa:notice:list', 'C', 1, 10),
  (2101, 2100, '公告新增', NULL, NULL, 'oa:notice:add', 'F', 1, 1),
  (2102, 2100, '公告修改', NULL, NULL, 'oa:notice:edit', 'F', 1, 2),
  (2103, 2100, '公告删除', NULL, NULL, 'oa:notice:remove', 'F', 1, 3),
  (2104, 2100, '公告发布', NULL, NULL, 'oa:notice:publish', 'F', 1, 4),
  (2105, 2100, '公告查看', NULL, NULL, 'oa:notice:query', 'F', 1, 5),
  (2200, 2000, '我的申请', 'apply', 'oa/apply/index', 'oa:apply:list', 'C', 1, 20),
  (2201, 2200, '申请新增', NULL, NULL, 'oa:apply:add', 'F', 1, 1),
  (2202, 2200, '申请修改', NULL, NULL, 'oa:apply:edit', 'F', 1, 2),
  (2203, 2200, '申请删除', NULL, NULL, 'oa:apply:remove', 'F', 1, 3),
  (2204, 2200, '提交审批', NULL, NULL, 'oa:apply:submit', 'F', 1, 4),
  (2205, 2200, '申请查看', NULL, NULL, 'oa:apply:query', 'F', 1, 5);

-- ---------- 工作流 ----------
INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (3000, 0, '审批中心', '/wf', NULL, NULL, 'M', 1, 30),
  (3100, 3000, '我的待办', 'todo', 'wf/todo/index', 'wf:task:todo', 'C', 1, 10),
  (3101, 3100, '同意', NULL, NULL, 'wf:task:approve', 'F', 1, 1),
  (3102, 3100, '驳回', NULL, NULL, 'wf:task:reject', 'F', 1, 2),
  (3103, 3100, '转办', NULL, NULL, 'wf:task:transfer', 'F', 1, 3),
  (3200, 3000, '我的已办', 'done', 'wf/done/index', 'wf:task:done', 'C', 1, 20),
  (3300, 3000, '流程实例', 'instance', 'wf/instance/index', 'wf:instance:query', 'C', 1, 30),
  (3301, 3300, '撤回流程', NULL, NULL, 'wf:instance:revoke', 'F', 1, 1);

-- ---------- 客户域（CRM） ----------
INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (4000, 0, '客户管理', '/crm', NULL, NULL, 'M', 1, 40),
  (4100, 4000, '客户列表', 'customer', 'crm/customer/index', 'crm:customer:list', 'C', 1, 10),
  (4101, 4100, '客户新增', NULL, NULL, 'crm:customer:add', 'F', 1, 1),
  (4102, 4100, '客户修改', NULL, NULL, 'crm:customer:edit', 'F', 1, 2),
  (4103, 4100, '客户删除', NULL, NULL, 'crm:customer:remove', 'F', 1, 3),
  (4104, 4100, '领取客户', NULL, NULL, 'crm:customer:claim', 'F', 1, 4),
  (4105, 4100, '分配客户', NULL, NULL, 'crm:customer:assign', 'F', 1, 5),
  (4106, 4100, '移入公海', NULL, NULL, 'crm:customer:toSea', 'F', 1, 6),
  (4107, 4100, '客户查看', NULL, NULL, 'crm:customer:query', 'F', 1, 7),
  (4200, 4000, '商机管理', 'opportunity', 'crm/opportunity/index', 'crm:opp:list', 'C', 1, 20),
  (4201, 4200, '商机新增', NULL, NULL, 'crm:opp:add', 'F', 1, 1),
  (4202, 4200, '商机修改', NULL, NULL, 'crm:opp:edit', 'F', 1, 2),
  (4203, 4200, '商机删除', NULL, NULL, 'crm:opp:remove', 'F', 1, 3),
  (4300, 4000, '跟进记录', 'follow', 'crm/follow/index', 'crm:follow:list', 'C', 1, 30),
  (4301, 4300, '跟进新增', NULL, NULL, 'crm:follow:add', 'F', 1, 1);

-- ---------- 合同域 ----------
INSERT INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (5000, 0, '合同管理', '/ct', NULL, NULL, 'M', 1, 50),
  (5100, 5000, '合同列表', 'contract', 'contract/index', 'ct:contract:list', 'C', 1, 10),
  (5101, 5100, '合同新增', NULL, NULL, 'ct:contract:add', 'F', 1, 1),
  (5102, 5100, '合同修改', NULL, NULL, 'ct:contract:edit', 'F', 1, 2),
  (5103, 5100, '合同删除', NULL, NULL, 'ct:contract:remove', 'F', 1, 3),
  (5104, 5100, '提交审批', NULL, NULL, 'ct:contract:submit', 'F', 1, 4),
  (5105, 5100, '合同归档', NULL, NULL, 'ct:contract:archive', 'F', 1, 5),
  (5106, 5100, '合同查看', NULL, NULL, 'ct:contract:query', 'F', 1, 6);
