-- Flyway 副本（勿手改）：源 = code/sql/yc_suite_schema.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：基线不做迁移回滚；整库重建走备份 yc_suite-pre-*.sql（见 DB-MIGRATION.md）
-- ============================================================
-- 慧淞信息技术一体化企业管理系统 V1.0 数据库脚本（基线）
-- 库：yc_suite  引擎：InnoDB  字符集：utf8mb4
-- 说明：本文件为 M1 基线，后续变更走 sql/migration/V<日期>__xxx.sql，不改本文件
-- ============================================================

SET NAMES utf8mb4;

-- ---------- 平台：组织 / 用户 / 权限 ----------

CREATE TABLE yc_sys_dept (
  id          BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  parent_id   BIGINT NOT NULL DEFAULT 0 COMMENT '上级部门',
  dept_name   VARCHAR(100) NOT NULL COMMENT '部门名称',
  leader_id   BIGINT NULL COMMENT '负责人',
  sort        INT NOT NULL DEFAULT 0 COMMENT '排序',
  status      TINYINT NOT NULL DEFAULT 1 COMMENT '0停用 1正常',
  tenant_id   BIGINT NOT NULL DEFAULT 0,
  create_by   BIGINT NULL, create_time DATETIME NULL,
  update_by   BIGINT NULL, update_time DATETIME NULL,
  del_flag    TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), KEY idx_parent (parent_id)
) COMMENT='部门';

CREATE TABLE yc_sys_user (
  id          BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  dept_id     BIGINT NULL COMMENT '部门',
  username    VARCHAR(64) NOT NULL COMMENT '登录账号',
  nickname    VARCHAR(64) NOT NULL COMMENT '姓名',
  password    VARCHAR(100) NOT NULL COMMENT 'BCrypt密文',
  mobile      VARCHAR(20) NULL,
  email       VARCHAR(100) NULL,
  status      TINYINT NOT NULL DEFAULT 1 COMMENT '0停用 1正常',
  tenant_id   BIGINT NOT NULL DEFAULT 0,
  create_by   BIGINT NULL, create_time DATETIME NULL,
  update_by   BIGINT NULL, update_time DATETIME NULL,
  del_flag    TINYINT NOT NULL DEFAULT 0,
  remark      VARCHAR(500) NULL,
  PRIMARY KEY (id), UNIQUE KEY uk_username (username), KEY idx_dept (dept_id)
) COMMENT='用户';

CREATE TABLE yc_sys_role (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  role_name   VARCHAR(64) NOT NULL COMMENT '角色名',
  role_key    VARCHAR(64) NOT NULL COMMENT '权限字符',
  data_scope  TINYINT NOT NULL DEFAULT 1 COMMENT '1全部 2本部门 3本部门及以下 4本人 5自定义',
  sort        INT NOT NULL DEFAULT 0,
  status      TINYINT NOT NULL DEFAULT 1,
  tenant_id   BIGINT NOT NULL DEFAULT 0,
  create_by   BIGINT NULL, create_time DATETIME NULL,
  update_by   BIGINT NULL, update_time DATETIME NULL,
  del_flag    TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), UNIQUE KEY uk_role_key (role_key)
) COMMENT='角色';

CREATE TABLE yc_sys_user_role (
  user_id BIGINT NOT NULL, role_id BIGINT NOT NULL,
  PRIMARY KEY (user_id, role_id)
) COMMENT='用户-角色';

CREATE TABLE yc_sys_menu (
  id        BIGINT NOT NULL AUTO_INCREMENT,
  parent_id BIGINT NOT NULL DEFAULT 0,
  menu_name VARCHAR(64) NOT NULL,
  path      VARCHAR(200) NULL COMMENT '路由地址',
  component VARCHAR(200) NULL COMMENT '组件路径',
  perms     VARCHAR(100) NULL COMMENT '权限标识',
  menu_type CHAR(1) NOT NULL COMMENT 'M目录 C菜单 F按钮',
  visible   TINYINT NOT NULL DEFAULT 1,
  sort      INT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), KEY idx_parent (parent_id)
) COMMENT='菜单权限';

CREATE TABLE yc_sys_role_menu (
  role_id BIGINT NOT NULL, menu_id BIGINT NOT NULL,
  PRIMARY KEY (role_id, menu_id)
) COMMENT='角色-菜单';

CREATE TABLE yc_sys_dict_type (
  id        BIGINT NOT NULL AUTO_INCREMENT,
  dict_name VARCHAR(100) NOT NULL,
  dict_type VARCHAR(100) NOT NULL COMMENT '字典编码',
  status    TINYINT NOT NULL DEFAULT 1,
  PRIMARY KEY (id), UNIQUE KEY uk_dict_type (dict_type)
) COMMENT='字典类型';

CREATE TABLE yc_sys_dict_data (
  id        BIGINT NOT NULL AUTO_INCREMENT,
  dict_type VARCHAR(100) NOT NULL,
  dict_label VARCHAR(100) NOT NULL,
  dict_value VARCHAR(100) NOT NULL,
  sort      INT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), KEY idx_type (dict_type)
) COMMENT='字典数据';

CREATE TABLE yc_sys_config (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  config_key  VARCHAR(100) NOT NULL,
  config_value VARCHAR(500) NULL,
  remark      VARCHAR(200) NULL,
  PRIMARY KEY (id), UNIQUE KEY uk_config_key (config_key)
) COMMENT='系统参数（如 crm.sea.recycle.days）';

CREATE TABLE yc_sys_oper_log (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  title       VARCHAR(100) NULL COMMENT '模块标题',
  business_type VARCHAR(20) NULL COMMENT 'INSERT/UPDATE/DELETE',
  method      VARCHAR(200) NULL,
  oper_id     BIGINT NULL,
  oper_name   VARCHAR(64) NULL,
  request_url VARCHAR(255) NULL,
  params      TEXT NULL,
  status      TINYINT NULL COMMENT '0失败 1成功',
  cost_ms     BIGINT NULL,
  oper_time   DATETIME NULL,
  PRIMARY KEY (id), KEY idx_time (oper_time), KEY idx_oper (oper_id)
) COMMENT='操作日志';

CREATE TABLE yc_sys_attachment (
  id         BIGINT NOT NULL AUTO_INCREMENT,
  file_name  VARCHAR(255) NOT NULL,
  file_path  VARCHAR(500) NOT NULL,
  file_size  BIGINT NULL,
  mime_type  VARCHAR(100) NULL,
  biz_type   VARCHAR(50) NULL COMMENT '业务类型',
  biz_id     BIGINT NULL COMMENT '业务ID',
  create_by  BIGINT NULL, create_time DATETIME NULL,
  del_flag   TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), KEY idx_biz (biz_type, biz_id)
) COMMENT='附件';

-- ---------- 工作流 ----------

CREATE TABLE yc_wf_def (
  id        BIGINT NOT NULL AUTO_INCREMENT,
  def_name  VARCHAR(100) NOT NULL,
  def_key   VARCHAR(64) NOT NULL,
  biz_type  VARCHAR(64) NULL,
  version   INT NOT NULL DEFAULT 1,
  status    TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1启用 2停用',
  node_json JSON NULL COMMENT '节点配置',
  tenant_id BIGINT NOT NULL DEFAULT 0,
  create_by BIGINT NULL, create_time DATETIME NULL,
  update_by BIGINT NULL, update_time DATETIME NULL,
  del_flag  TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), UNIQUE KEY uk_def_key_ver (def_key, version)
) COMMENT='流程定义';

CREATE TABLE yc_wf_instance (
  id         BIGINT NOT NULL AUTO_INCREMENT,
  def_id     BIGINT NULL,
  def_key    VARCHAR(64) NOT NULL,
  biz_type   VARCHAR(64) NULL,
  biz_id     BIGINT NULL,
  title      VARCHAR(200) NULL,
  status     TINYINT NOT NULL DEFAULT 0 COMMENT '0审批中 1通过 2驳回 3撤销',
  start_by   BIGINT NOT NULL,
  start_time DATETIME NULL, end_time DATETIME NULL,
  tenant_id  BIGINT NOT NULL DEFAULT 0,
  create_time DATETIME NULL, del_flag TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), KEY idx_biz (biz_type, biz_id), KEY idx_start (start_by)
) COMMENT='流程实例';

CREATE TABLE yc_wf_task (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  instance_id BIGINT NOT NULL,
  node_name   VARCHAR(100) NULL,
  assignee_id BIGINT NULL,
  assignee_type VARCHAR(20) NULL,
  status      TINYINT NOT NULL DEFAULT 0 COMMENT '0待办 1已办 2加签 3抄送',
  action      VARCHAR(20) NULL,
  opinion     VARCHAR(500) NULL,
  handle_time DATETIME NULL,
  due_time    DATETIME NULL,
  tenant_id   BIGINT NOT NULL DEFAULT 0,
  create_time DATETIME NULL, del_flag TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), KEY idx_inst (instance_id), KEY idx_assignee (assignee_id, status)
) COMMENT='流程任务';

CREATE TABLE yc_wf_record (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  instance_id BIGINT NOT NULL,
  task_id     BIGINT NULL,
  node_name   VARCHAR(100) NULL,
  operator_id BIGINT NULL,
  action      VARCHAR(20) NULL,
  opinion     VARCHAR(500) NULL,
  record_time DATETIME NULL,
  PRIMARY KEY (id), KEY idx_inst (instance_id)
) COMMENT='审批流转记录';

-- ---------- 合同 ----------

CREATE TABLE yc_ct_contract (
  id            BIGINT NOT NULL AUTO_INCREMENT,
  contract_no   VARCHAR(64) NOT NULL,
  contract_name VARCHAR(200) NOT NULL,
  category      VARCHAR(20) NULL COMMENT 'sale/purchase/other',
  customer_id   BIGINT NULL,
  customer_name VARCHAR(200) NULL COMMENT '冗余对方名称',
  amount        DECIMAL(18,2) NOT NULL DEFAULT 0,
  sign_date     DATE NULL, start_date DATE NULL, end_date DATE NULL,
  owner_id      BIGINT NULL, dept_id BIGINT NULL,
  status        TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1审批中 2已生效 3已终止 4已归档',
  sign_type     TINYINT NOT NULL DEFAULT 0 COMMENT '0线下 1电子签',
  tenant_id     BIGINT NOT NULL DEFAULT 0,
  create_by BIGINT NULL, create_time DATETIME NULL,
  update_by BIGINT NULL, update_time DATETIME NULL,
  del_flag  TINYINT NOT NULL DEFAULT 0, remark VARCHAR(500) NULL,
  PRIMARY KEY (id), UNIQUE KEY uk_contract_no (contract_no),
  KEY idx_customer (customer_id), KEY idx_owner (owner_id), KEY idx_end (end_date)
) COMMENT='合同主表';

CREATE TABLE yc_ct_item (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  contract_id BIGINT NOT NULL,
  item_name   VARCHAR(200) NOT NULL,
  spec        VARCHAR(200) NULL,
  qty         DECIMAL(18,4) NOT NULL DEFAULT 0,
  price       DECIMAL(18,2) NOT NULL DEFAULT 0,
  amount      DECIMAL(18,2) NOT NULL DEFAULT 0,
  sort        INT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), KEY idx_contract (contract_id)
) COMMENT='合同明细';

CREATE TABLE yc_ct_remind (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  contract_id BIGINT NOT NULL,
  remind_type TINYINT NOT NULL COMMENT '1到期 2付款节点 3续签',
  remind_date DATE NOT NULL,
  content     VARCHAR(300) NULL,
  status      TINYINT NOT NULL DEFAULT 0 COMMENT '0待提醒 1已提醒 2忽略',
  PRIMARY KEY (id), KEY idx_date_status (remind_date, status)
) COMMENT='履约提醒';

-- ---------- CRM ----------

CREATE TABLE yc_crm_customer (
  id            BIGINT NOT NULL AUTO_INCREMENT,
  customer_no   VARCHAR(64) NULL,
  customer_name VARCHAR(200) NOT NULL,
  industry      VARCHAR(50) NULL,
  level         TINYINT NOT NULL DEFAULT 3 COMMENT '1~5',
  source        VARCHAR(30) NULL,
  owner_id      BIGINT NULL, dept_id BIGINT NULL,
  in_sea        TINYINT NOT NULL DEFAULT 0 COMMENT '0私有 1公海',
  sea_in_time   DATETIME NULL, last_follow DATETIME NULL,
  tenant_id     BIGINT NOT NULL DEFAULT 0,
  create_by BIGINT NULL, create_time DATETIME NULL,
  update_by BIGINT NULL, update_time DATETIME NULL,
  del_flag  TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), KEY idx_owner (owner_id), KEY idx_sea (in_sea, sea_in_time)
) COMMENT='CRM客户';

CREATE TABLE yc_crm_opportunity (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  opp_no      VARCHAR(64) NULL,
  opp_name    VARCHAR(200) NOT NULL,
  customer_id BIGINT NOT NULL,
  amount      DECIMAL(18,2) NOT NULL DEFAULT 0,
  stage       TINYINT NOT NULL DEFAULT 0 COMMENT '0初步 1需求 2方案 3报价 4谈判 5赢单 -1输单',
  win_rate    INT NOT NULL DEFAULT 0,
  expect_date DATE NULL, owner_id BIGINT NULL,
  tenant_id   BIGINT NOT NULL DEFAULT 0,
  create_by BIGINT NULL, create_time DATETIME NULL,
  update_by BIGINT NULL, update_time DATETIME NULL,
  del_flag  TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), KEY idx_customer (customer_id), KEY idx_owner (owner_id)
) COMMENT='商机';

CREATE TABLE yc_crm_follow (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  biz_type    VARCHAR(20) NULL COMMENT 'customer/opportunity',
  biz_id      BIGINT NULL,
  follow_type TINYINT NULL COMMENT '1电话 2拜访 3邮件 4其他',
  content     VARCHAR(1000) NULL,
  next_time   DATETIME NULL COMMENT '下次跟进时间',
  create_by   BIGINT NULL, create_time DATETIME NULL,
  del_flag    TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), KEY idx_biz (biz_type, biz_id)
) COMMENT='跟进记录';

-- ---------- ERP ----------

CREATE TABLE yc_erp_material (
  id            BIGINT NOT NULL AUTO_INCREMENT,
  material_no   VARCHAR(64) NOT NULL,
  material_name VARCHAR(200) NOT NULL,
  category_id   BIGINT NULL,
  spec          VARCHAR(200) NULL,
  unit          VARCHAR(20) NULL,
  safe_stock    DECIMAL(18,4) NOT NULL DEFAULT 0,
  price         DECIMAL(18,2) NOT NULL DEFAULT 0,
  status        TINYINT NOT NULL DEFAULT 1,
  tenant_id     BIGINT NOT NULL DEFAULT 0,
  create_by BIGINT NULL, create_time DATETIME NULL,
  update_by BIGINT NULL, update_time DATETIME NULL,
  del_flag  TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), UNIQUE KEY uk_material_no (material_no)
) COMMENT='物料';

CREATE TABLE yc_erp_warehouse (
  id        BIGINT NOT NULL AUTO_INCREMENT,
  wh_name   VARCHAR(100) NOT NULL,
  wh_code   VARCHAR(64) NULL,
  address   VARCHAR(200) NULL,
  status    TINYINT NOT NULL DEFAULT 1,
  PRIMARY KEY (id)
) COMMENT='仓库';

CREATE TABLE yc_erp_stock (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  material_id  BIGINT NOT NULL,
  warehouse_id BIGINT NOT NULL,
  batch_no     VARCHAR(64) NULL,
  qty          DECIMAL(18,4) NOT NULL DEFAULT 0,
  lock_qty     DECIMAL(18,4) NOT NULL DEFAULT 0,
  tenant_id    BIGINT NOT NULL DEFAULT 0,
  update_time  DATETIME NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_stock (material_id, warehouse_id, batch_no),
  KEY idx_warehouse (warehouse_id)
) COMMENT='库存';

CREATE TABLE yc_erp_stock_txn (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  material_id  BIGINT NOT NULL,
  warehouse_id BIGINT NOT NULL,
  txn_type     TINYINT NOT NULL COMMENT '1入库 2出库 3调拨入 4调拨出 5盘盈 6盘亏',
  biz_type     VARCHAR(30) NULL, biz_id BIGINT NULL,
  qty          DECIMAL(18,4) NOT NULL,
  before_qty   DECIMAL(18,4) NULL, after_qty DECIMAL(18,4) NULL,
  txn_time     DATETIME NULL,
  tenant_id    BIGINT NOT NULL DEFAULT 0,
  create_by    BIGINT NULL, create_time DATETIME NULL,
  PRIMARY KEY (id), KEY idx_material (material_id), KEY idx_biz (biz_type, biz_id)
) COMMENT='库存流水';

CREATE TABLE yc_erp_supplier (
  id            BIGINT NOT NULL AUTO_INCREMENT,
  supplier_no   VARCHAR(64) NULL,
  supplier_name VARCHAR(200) NOT NULL,
  contact       VARCHAR(64) NULL,
  mobile        VARCHAR(20) NULL,
  status        TINYINT NOT NULL DEFAULT 1,
  tenant_id     BIGINT NOT NULL DEFAULT 0,
  create_time   DATETIME NULL, del_flag TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id)
) COMMENT='供应商';

CREATE TABLE yc_erp_purchase (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  order_no     VARCHAR(64) NOT NULL,
  supplier_id  BIGINT NOT NULL,
  total_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
  status       TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1待收货 2部分收货 3已完成 4已取消',
  order_date   DATE NULL, expect_date DATE NULL,
  tenant_id    BIGINT NOT NULL DEFAULT 0,
  create_by BIGINT NULL, create_time DATETIME NULL,
  del_flag  TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), UNIQUE KEY uk_order_no (order_no), KEY idx_supplier (supplier_id)
) COMMENT='采购订单';

CREATE TABLE yc_erp_purchase_item (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  purchase_id BIGINT NOT NULL,
  material_id BIGINT NOT NULL,
  qty         DECIMAL(18,4) NOT NULL DEFAULT 0,
  received_qty DECIMAL(18,4) NOT NULL DEFAULT 0,
  price       DECIMAL(18,2) NOT NULL DEFAULT 0,
  amount      DECIMAL(18,2) NOT NULL DEFAULT 0,
  PRIMARY KEY (id), KEY idx_purchase (purchase_id)
) COMMENT='采购订单明细';

-- ---------- MES ----------

CREATE TABLE yc_mes_workorder (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  wo_no       VARCHAR(64) NOT NULL,
  material_id BIGINT NOT NULL,
  plan_qty    DECIMAL(18,4) NOT NULL DEFAULT 0,
  done_qty    DECIMAL(18,4) NOT NULL DEFAULT 0,
  ng_qty      DECIMAL(18,4) NOT NULL DEFAULT 0,
  status      TINYINT NOT NULL DEFAULT 0 COMMENT '0待生产 1生产中 2完工 3关闭',
  plan_start  DATETIME NULL, plan_end DATETIME NULL,
  workshop    VARCHAR(50) NULL,
  tenant_id   BIGINT NOT NULL DEFAULT 0,
  create_by BIGINT NULL, create_time DATETIME NULL,
  del_flag  TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id), UNIQUE KEY uk_wo_no (wo_no), KEY idx_status (status)
) COMMENT='生产工单';

CREATE TABLE yc_mes_process (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  workorder_id BIGINT NOT NULL,
  process_name VARCHAR(100) NOT NULL,
  seq          INT NOT NULL DEFAULT 0 COMMENT '工序顺序',
  std_hours    DECIMAL(10,2) NULL COMMENT '标准工时',
  PRIMARY KEY (id), KEY idx_wo (workorder_id)
) COMMENT='工序';

CREATE TABLE yc_mes_report (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  workorder_id BIGINT NOT NULL,
  process_id   BIGINT NULL,
  reporter_id  BIGINT NOT NULL,
  good_qty     DECIMAL(18,4) NOT NULL DEFAULT 0,
  ng_qty       DECIMAL(18,4) NOT NULL DEFAULT 0,
  work_hours   DECIMAL(10,2) NOT NULL DEFAULT 0,
  report_time  DATETIME NULL,
  tenant_id    BIGINT NOT NULL DEFAULT 0,
  create_time  DATETIME NULL,
  PRIMARY KEY (id), KEY idx_wo (workorder_id)
) COMMENT='报工记录';
