-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261005200000__sys_role_dept.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见本文件头部回滚块 / code/sql/rollback/
-- 角色-自定义数据权限部门（数据权限档位 5「自定义」）
-- M3 批一 P03 数据权限；纯新增表，无 DDL 变更既有表。
CREATE TABLE IF NOT EXISTS yc_sys_role_dept (
  role_id BIGINT NOT NULL COMMENT '角色',
  dept_id BIGINT NOT NULL COMMENT '部门',
  PRIMARY KEY (role_id, dept_id),
  KEY idx_dept (dept_id)
) COMMENT='角色-自定义数据权限部门';
