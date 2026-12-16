-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261215140000__sys_menu_seed.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：菜单种子不单独回滚，重装即可
-- ============================================================
-- V20261215140000：菜单种子（全新安装时菜单表为空，系统没有任何入口）
-- 来源：生产库 yc_sys_menu 全量导出，INSERT IGNORE 保证幂等。
-- 注意：本表只有 9 列（无 tenant_id / create_time / del_flag），别照抄别的表。
-- 回滚：DELETE FROM yc_sys_menu WHERE id BETWEEN 1000 AND 7199;
-- ============================================================

SET NAMES utf8mb4;

INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1000,0,'系统管理','/system',NULL,NULL,'M',1,90);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1050,1000,'部门管理','dept','system/dept/index','sys:dept:list','C',1,5);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1051,1050,'部门新增',NULL,NULL,'sys:dept:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1052,1050,'部门修改',NULL,NULL,'sys:dept:edit','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1053,1050,'部门删除',NULL,NULL,'sys:dept:remove','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1100,1000,'用户管理','user','system/UserList','sys:user:list','C',1,10);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1101,1100,'用户新增',NULL,NULL,'sys:user:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1102,1100,'用户修改',NULL,NULL,'sys:user:edit','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1103,1100,'用户删除',NULL,NULL,'sys:user:remove','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1104,1100,'重置密码',NULL,NULL,'sys:user:resetPwd','F',1,4);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1200,1000,'角色管理','role','system/RoleList','sys:role:list','C',1,20);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1201,1200,'角色新增',NULL,NULL,'sys:role:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1202,1200,'角色修改',NULL,NULL,'sys:role:edit','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1203,1200,'角色删除',NULL,NULL,'sys:role:remove','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1300,1000,'菜单管理','menu','system/MenuList','sys:menu:list','C',1,30);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1301,1300,'菜单新增',NULL,NULL,'sys:menu:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1302,1300,'菜单修改',NULL,NULL,'sys:menu:edit','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1303,1300,'菜单删除',NULL,NULL,'sys:menu:remove','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1400,1000,'字典管理','dict','system/dict/index','sys:dict:list','C',0,40);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1401,1400,'字典维护',NULL,NULL,'sys:dict:edit','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1500,1000,'参数设置','config','system/config/index','sys:config:list','C',0,50);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1501,1500,'参数维护',NULL,NULL,'sys:config:edit','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1600,1000,'操作日志','log','system/LogList','sys:log:list','C',1,60);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1601,1600,'日志清理',NULL,NULL,'sys:log:remove','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1700,1000,'部门管理','dept','system/DeptList','sys:dept:list','C',1,35);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1701,1700,'部门新增',NULL,NULL,'sys:dept:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1702,1700,'部门修改',NULL,NULL,'sys:dept:edit','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (1703,1700,'部门删除',NULL,NULL,'sys:dept:remove','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2000,0,'办公协同','/oa',NULL,NULL,'M',1,20);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2100,2000,'公告通知','notice','oa/NoticeList','oa:notice:list','C',1,10);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2101,2100,'公告新增',NULL,NULL,'oa:notice:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2102,2100,'公告修改',NULL,NULL,'oa:notice:edit','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2103,2100,'公告删除',NULL,NULL,'oa:notice:remove','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2104,2100,'公告发布',NULL,NULL,'oa:notice:publish','F',1,4);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2105,2100,'公告查看',NULL,NULL,'oa:notice:query','F',1,5);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2200,2000,'我的申请','apply','oa/ApplyList','oa:apply:list','C',1,20);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2201,2200,'申请新增',NULL,NULL,'oa:apply:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2202,2200,'申请修改',NULL,NULL,'oa:apply:edit','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2203,2200,'申请删除',NULL,NULL,'oa:apply:remove','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2204,2200,'提交审批',NULL,NULL,'oa:apply:submit','F',1,4);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2205,2200,'申请查看',NULL,NULL,'oa:apply:query','F',1,5);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2300,2000,'电子签章','seal','oa/SealList','oa:seal:list','C',1,30);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2301,2300,'发起签章',NULL,NULL,'oa:seal:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2302,2300,'签署',NULL,NULL,'oa:seal:sign','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2303,2300,'签章查询',NULL,NULL,'oa:seal:query','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (2304,2300,'验签',NULL,NULL,'oa:seal:verify','F',1,4);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (3000,0,'审批中心','/wf',NULL,NULL,'M',1,30);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (3100,3000,'我的待办','todo','wf/TodoList','wf:task:todo','C',1,10);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (3101,3100,'同意',NULL,NULL,'wf:task:approve','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (3102,3100,'驳回',NULL,NULL,'wf:task:reject','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (3103,3100,'转办',NULL,NULL,'wf:task:transfer','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (3200,3000,'我的已办','done','wf/done/index','wf:task:done','C',0,20);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (3300,3000,'流程实例','instance','wf/instance/index','wf:instance:query','C',0,30);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (3301,3300,'撤回流程',NULL,NULL,'wf:instance:revoke','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (3400,3000,'流程定义','def','wf/def/index','wf:def:view','C',1,40);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (3401,3400,'定义维护',NULL,NULL,'wf:def:edit','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (3402,3400,'定义发布',NULL,NULL,'wf:def:publish','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4000,0,'客户管理','/crm',NULL,NULL,'M',1,40);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4100,4000,'客户列表','customer','crm/CustomerList','crm:customer:list','C',1,10);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4101,4100,'客户新增',NULL,NULL,'crm:customer:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4102,4100,'客户修改',NULL,NULL,'crm:customer:edit','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4103,4100,'客户删除',NULL,NULL,'crm:customer:remove','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4104,4100,'领取客户',NULL,NULL,'crm:customer:claim','F',1,4);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4105,4100,'分配客户',NULL,NULL,'crm:customer:assign','F',1,5);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4106,4100,'移入公海',NULL,NULL,'crm:customer:toSea','F',1,6);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4107,4100,'客户查看',NULL,NULL,'crm:customer:query','F',1,7);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4200,4000,'商机管理','opportunity','crm/OpportunityList','crm:opp:list','C',1,20);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4201,4200,'商机新增',NULL,NULL,'crm:opp:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4202,4200,'商机修改',NULL,NULL,'crm:opp:edit','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4203,4200,'商机删除',NULL,NULL,'crm:opp:remove','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4300,4000,'跟进记录','follow','crm/follow/index','crm:follow:list','C',0,30);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (4301,4300,'跟进新增',NULL,NULL,'crm:follow:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (5000,0,'合同管理','/ct',NULL,NULL,'M',1,50);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (5100,5000,'合同列表','contract','contract/ContractList','ct:contract:list','C',1,10);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (5101,5100,'合同新增',NULL,NULL,'ct:contract:add','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (5102,5100,'合同修改',NULL,NULL,'ct:contract:edit','F',1,2);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (5103,5100,'合同删除',NULL,NULL,'ct:contract:remove','F',1,3);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (5104,5100,'提交审批',NULL,NULL,'ct:contract:submit','F',1,4);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (5105,5100,'合同归档',NULL,NULL,'ct:contract:archive','F',1,5);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (5106,5100,'合同查看',NULL,NULL,'ct:contract:query','F',1,6);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (6000,0,'生产制造','/mes',NULL,NULL,'M',1,60);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (6100,6000,'生产工单','workorder','mes/WorkorderList','mes:order:list','C',1,10);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (6200,1000,'运维台','ops','system/OpsConsole',NULL,'C',1,70);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (6201,6200,'运维查看',NULL,NULL,'system:ops:view','F',1,1);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (7000,0,'进销存','/erp',NULL,NULL,'M',1,70);
INSERT IGNORE INTO yc_sys_menu (id,parent_id,menu_name,path,component,perms,menu_type,visible,sort) VALUES (7100,7000,'物料资料','material','erp/MaterialList','erp:material:list','C',1,10);
