-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216180000__oa_schedule.sql
-- ============================================================
-- V20261216180000：日程管理（B6-4）
--
-- 功能：个人/部门日程、全天事件、提醒、按日期区间查询（月视图）
-- 回滚：DROP TABLE yc_schedule; DELETE FROM yc_sys_menu WHERE id BETWEEN 8310 AND 8313;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_schedule (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  title       VARCHAR(200) NOT NULL,
  content     VARCHAR(1000) NULL,
  start_time  DATETIME     NOT NULL,
  end_time    DATETIME     NOT NULL,
  all_day     TINYINT      NOT NULL DEFAULT 0 COMMENT '1 全天事件',
  location    VARCHAR(200) NULL,
  owner_id    BIGINT       NOT NULL COMMENT '创建人',
  dept_id     BIGINT       NULL,
  /** PRIVATE 仅自己 / DEPT 本部门 / PUBLIC 全员可见 */
  scope       VARCHAR(16)  NOT NULL DEFAULT 'PRIVATE',
  remind_min  INT          NULL COMMENT '提前多少分钟提醒，空则无',
  color       VARCHAR(16)  NULL COMMENT '颜色标记',
  tenant_id   BIGINT       NOT NULL DEFAULT 0,
  create_time DATETIME     NULL,
  update_time DATETIME     NULL,
  del_flag    TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_owner_time (owner_id, start_time),
  KEY idx_dept_time (dept_id, start_time)
) COMMENT='日程';

INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8310, 2000, '日程安排', 'schedule', 'oa/ScheduleList', 'oa:sch:list', 'C', 1, 12),
  (8311, 8310, '新建日程', '',         NULL,              'oa:sch:add',  'F', 1, 1),
  (8312, 8310, '编辑',     '',         NULL,              'oa:sch:edit', 'F', 1, 2),
  (8313, 8310, '删除',     '',         NULL,              'oa:sch:del',  'F', 1, 3);
