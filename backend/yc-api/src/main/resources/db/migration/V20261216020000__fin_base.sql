-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216020000__fin_base.sql
-- 回滚：见 code/sql/rollback/R20261216020000__fin_base.rollback.sql
-- ============================================================
-- V20261216020000：财务模块地基（菜单 + 会计科目 + 预置小企业准则科目）
-- 依据：13_YC系统迭代/30_YC会计引擎设计.md
-- 回滚：DROP TABLE yc_fin_account; DELETE FROM yc_sys_menu WHERE id BETWEEN 8000 AND 8099;
-- ============================================================

SET NAMES utf8mb4;

-- 1. 会计科目
CREATE TABLE IF NOT EXISTS yc_fin_account (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  account_code VARCHAR(32)  NOT NULL COMMENT '科目编码，如 1002 / 100201',
  account_name VARCHAR(100) NOT NULL COMMENT '科目名称',
  parent_code  VARCHAR(32)  NULL COMMENT '上级科目编码',
  level        TINYINT      NOT NULL DEFAULT 1 COMMENT '1/2/3 级',
  category     VARCHAR(16)  NOT NULL COMMENT 'ASSET 资产/LIABILITY 负债/EQUITY 权益/COST 成本/PROFIT 损益',
  direction    VARCHAR(8)   NOT NULL COMMENT 'DEBIT 借方余额 / CREDIT 贷方余额',
  is_detail    TINYINT      NOT NULL DEFAULT 1 COMMENT '1 末级可记账 / 0 汇总科目',
  is_cash      TINYINT      NOT NULL DEFAULT 0 COMMENT '现金类（出纳用）',
  is_bank      TINYINT      NOT NULL DEFAULT 0 COMMENT '银行类（出纳用）',
  aux_types    VARCHAR(64)  NULL COMMENT '辅助核算：DEPT/CUSTOMER/SUPPLIER/PROJECT',
  status       TINYINT      NOT NULL DEFAULT 1,
  tenant_id    BIGINT       NOT NULL DEFAULT 0,
  create_time  DATETIME     NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_fin_account (tenant_id, account_code),
  KEY idx_parent (parent_code)
) COMMENT='会计科目';

-- 2. 预置小企业会计准则科目
INSERT IGNORE INTO yc_fin_account (account_code, account_name, parent_code, level, category, direction, is_detail, is_cash, is_bank, aux_types, tenant_id, create_time) VALUES
('1001', '库存现金',       NULL,   1, 'ASSET',     'DEBIT',  1, 1, 0, NULL, 0, NOW()),
('1002', '银行存款',       NULL,   1, 'ASSET',     'DEBIT',  0, 0, 1, NULL, 0, NOW()),
('100201', '基本户',       '1002', 2, 'ASSET',     'DEBIT',  1, 0, 1, NULL, 0, NOW()),
('100202', '一般户',       '1002', 2, 'ASSET',     'DEBIT',  1, 0, 1, NULL, 0, NOW()),
('1122', '应收账款',       NULL,   1, 'ASSET',     'DEBIT',  1, 0, 0, 'CUSTOMER', 0, NOW()),
('1123', '预付账款',       NULL,   1, 'ASSET',     'DEBIT',  1, 0, 0, 'SUPPLIER', 0, NOW()),
('1221', '其他应收款',     NULL,   1, 'ASSET',     'DEBIT',  1, 0, 0, NULL, 0, NOW()),
('1403', '原材料',         NULL,   1, 'ASSET',     'DEBIT',  1, 0, 0, NULL, 0, NOW()),
('1405', '库存商品',       NULL,   1, 'ASSET',     'DEBIT',  1, 0, 0, NULL, 0, NOW()),
('1601', '固定资产',       NULL,   1, 'ASSET',     'DEBIT',  1, 0, 0, NULL, 0, NOW()),
('1602', '累计折旧',       NULL,   1, 'ASSET',     'CREDIT', 1, 0, 0, NULL, 0, NOW()),
('2202', '应付账款',       NULL,   1, 'LIABILITY', 'CREDIT', 1, 0, 0, 'SUPPLIER', 0, NOW()),
('2203', '预收账款',       NULL,   1, 'LIABILITY', 'CREDIT', 1, 0, 0, 'CUSTOMER', 0, NOW()),
('2211', '应付职工薪酬',   NULL,   1, 'LIABILITY', 'CREDIT', 1, 0, 0, NULL, 0, NOW()),
('2221', '应交税费',       NULL,   1, 'LIABILITY', 'CREDIT', 0, 0, 0, NULL, 0, NOW()),
('222101', '应交增值税',   '2221', 2, 'LIABILITY', 'CREDIT', 1, 0, 0, NULL, 0, NOW()),
('222102', '应交企业所得税','2221', 2, 'LIABILITY', 'CREDIT', 1, 0, 0, NULL, 0, NOW()),
('2241', '其他应付款',     NULL,   1, 'LIABILITY', 'CREDIT', 1, 0, 0, NULL, 0, NOW()),
('3001', '实收资本',       NULL,   1, 'EQUITY',    'CREDIT', 1, 0, 0, NULL, 0, NOW()),
('3103', '本年利润',       NULL,   1, 'EQUITY',    'CREDIT', 1, 0, 0, NULL, 0, NOW()),
('3104', '利润分配',       NULL,   1, 'EQUITY',    'CREDIT', 1, 0, 0, NULL, 0, NOW()),
('4001', '生产成本',       NULL,   1, 'COST',      'DEBIT',  1, 0, 0, NULL, 0, NOW()),
('4101', '制造费用',       NULL,   1, 'COST',      'DEBIT',  1, 0, 0, NULL, 0, NOW()),
('5001', '主营业务收入',   NULL,   1, 'PROFIT',    'CREDIT', 1, 0, 0, NULL, 0, NOW()),
('5401', '主营业务成本',   NULL,   1, 'PROFIT',    'DEBIT',  1, 0, 0, NULL, 0, NOW()),
('5602', '管理费用',       NULL,   1, 'PROFIT',    'DEBIT',  0, 0, 0, 'DEPT', 0, NOW()),
('560201', '办公费',       '5602', 2, 'PROFIT',    'DEBIT',  1, 0, 0, 'DEPT', 0, NOW()),
('560202', '差旅费',       '5602', 2, 'PROFIT',    'DEBIT',  1, 0, 0, 'DEPT', 0, NOW()),
('560203', '业务招待费',   '5602', 2, 'PROFIT',    'DEBIT',  1, 0, 0, 'DEPT', 0, NOW()),
('560204', '工资',         '5602', 2, 'PROFIT',    'DEBIT',  1, 0, 0, 'DEPT', 0, NOW()),
('5603', '销售费用',       NULL,   1, 'PROFIT',    'DEBIT',  1, 0, 0, 'DEPT', 0, NOW()),
('5604', '财务费用',       NULL,   1, 'PROFIT',    'DEBIT',  1, 0, 0, NULL, 0, NOW()),
('5901', '营业外收入',     NULL,   1, 'PROFIT',    'CREDIT', 1, 0, 0, NULL, 0, NOW()),
('5902', '营业外支出',     NULL,   1, 'PROFIT',    'DEBIT',  1, 0, 0, NULL, 0, NOW());

-- 3. 财务菜单
INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8000, 0,    '财务管理',   '/fin',           NULL,                          NULL,              'M', 1, 8),
  (8001, 8000, '会计科目',   'account',        'fin/AccountList',             'fin:account:list','C', 1, 1),
  (8002, 8000, '凭证管理',   'voucher',        'fin/VoucherList',             'fin:voucher:list','C', 1, 2),
  (8003, 8000, '费用报销',   'expense',        'fin/ExpenseList',             'fin:expense:list','C', 1, 3),
  (8004, 8000, '借款管理',   'loan',           'fin/LoanList',                'fin:loan:list',   'C', 1, 4),
  (8005, 8000, '发票管理',   'invoice',        'fin/InvoiceList',             'fin:invoice:list','C', 1, 5),
  (8006, 8000, '预算管理',   'budget',         'fin/BudgetList',              'fin:budget:list', 'C', 1, 6),
  (8007, 8000, '账簿',       'ledger',         'fin/LedgerList',              'fin:ledger:view', 'C', 1, 7),
  (8008, 8000, '出纳',       'cash',           'fin/CashList',                'fin:cash:list',   'C', 1, 8),
  (8009, 8000, '财务报表',   'report',         'fin/ReportList',              'fin:report:view', 'C', 1, 9),
  (8010, 8000, '结算管理',   'settle',         'fin/SettleList',              'fin:settle:list', 'C', 1, 10),
  (8021, 8001, '科目新增',   '',               NULL,                          'fin:account:add', 'F', 1, 1),
  (8022, 8001, '科目编辑',   '',               NULL,                          'fin:account:edit','F', 1, 2),
  (8023, 8002, '凭证录入',   '',               NULL,                          'fin:voucher:add', 'F', 1, 1),
  (8024, 8002, '凭证审核',   '',               NULL,                          'fin:voucher:audit','F',1, 2),
  (8025, 8002, '凭证记账',   '',               NULL,                          'fin:voucher:post','F', 1, 3),
  (8026, 8003, '报销提交',   '',               NULL,                          'fin:expense:add', 'F', 1, 1),
  (8027, 8003, '报销打款',   '',               NULL,                          'fin:expense:pay', 'F', 1, 2),
  (8028, 8010, '结算上传',   '',               NULL,                          'fin:settle:upload','F',1, 1);
