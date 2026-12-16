-- 初始化数据（开发/演示环境）
-- 注意：admin 初始口令请由环境变量/首次部署脚本注入并强制首次改密；
--       禁止使用默认固定口令（版权登记/安全要求），下方 password 仅为 BCrypt 占位散列。
USE yc_suite;

INSERT INTO yc_sys_dept (id, parent_id, dept_name, sort, status) VALUES
  (1, 0, '慧淞信息技术', 0, 1),
  (2, 1, '技术部', 1, 1),
  (3, 1, '销售部', 2, 1);

INSERT INTO yc_sys_user (id, dept_id, username, nickname, password, status, tenant_id) VALUES
  (1, 1, 'admin', '系统管理员', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', 1, 0);

INSERT INTO yc_sys_role (id, role_name, role_key, data_scope, sort, status) VALUES
  (1, '超级管理员', 'admin', 1, 0, 1),
  (2, '销售主管', 'crm_sales_lead', 3, 1, 1);

INSERT INTO yc_sys_user_role (user_id, role_id) VALUES (1, 1);

INSERT INTO yc_sys_dict_type (dict_name, dict_type) VALUES
  ('合同状态', 'ct_contract_status'),
  ('合同类别', 'ct_contract_category'),
  ('商机阶段', 'crm_opp_stage'),
  ('库存事务类型', 'erp_stock_txn_type'),
  ('工单状态', 'mes_wo_status');

INSERT INTO yc_sys_dict_data (dict_type, dict_label, dict_value, sort) VALUES
  ('ct_contract_status', '草稿', '0', 0),
  ('ct_contract_status', '审批中', '1', 1),
  ('ct_contract_status', '已生效', '2', 2),
  ('ct_contract_status', '已终止', '3', 3),
  ('ct_contract_status', '已归档', '4', 4),
  ('ct_contract_category', '销售合同', 'sale', 0),
  ('ct_contract_category', '采购合同', 'purchase', 1),
  ('crm_opp_stage', '输单', '-1', -1),
  ('crm_opp_stage', '初步接触', '0', 0),
  ('crm_opp_stage', '赢单', '5', 5),
  ('erp_stock_txn_type', '入库', '1', 1),
  ('erp_stock_txn_type', '出库', '2', 2),
  ('mes_wo_status', '待生产', '0', 0),
  ('mes_wo_status', '完工', '2', 2);

INSERT INTO yc_sys_config (config_key, config_value, remark) VALUES
  ('crm.sea.recycle.days', '30', '公海闲置回收天数'),
  ('ct.remind.ahead.days', '30', '合同到期提前提醒天数'),
  ('wf.contract.amount.gm', '200000', '合同需总经理审批的金额阈值');
