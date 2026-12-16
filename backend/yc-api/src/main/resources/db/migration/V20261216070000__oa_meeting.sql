-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261216070000__oa_meeting.sql
-- ============================================================
-- V20261216070000：会议管理（B2 政企刚需之一）
--
-- 功能：会议室台账、会议发起（时间冲突校验）、参会人、纪要、我的会议
-- 回滚：DROP TABLE yc_meeting_attendee; DROP TABLE yc_meeting; DROP TABLE yc_meeting_room;
--       DELETE FROM yc_sys_menu WHERE id BETWEEN 8200 AND 8209;
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS yc_meeting_room (
  id          BIGINT NOT NULL AUTO_INCREMENT,
  room_name   VARCHAR(64)  NOT NULL COMMENT '会议室名',
  location    VARCHAR(128) NULL COMMENT '位置',
  capacity    INT          NOT NULL DEFAULT 10 COMMENT '容纳人数',
  equipment   VARCHAR(255) NULL COMMENT '设备：投影/视频会议/白板',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 可用 0 停用',
  tenant_id   BIGINT       NOT NULL DEFAULT 0,
  create_time DATETIME     NULL,
  PRIMARY KEY (id),
  KEY idx_status (status)
) COMMENT='会议室';

CREATE TABLE IF NOT EXISTS yc_meeting (
  id           BIGINT NOT NULL AUTO_INCREMENT,
  meeting_no   VARCHAR(32)  NOT NULL COMMENT '会议号 HY202612-0001',
  title        VARCHAR(200) NOT NULL COMMENT '会议主题',
  room_id      BIGINT       NULL COMMENT '会议室',
  location     VARCHAR(128) NULL COMMENT '地点（无会议室时手填）',
  start_time   DATETIME     NOT NULL COMMENT '开始',
  end_time     DATETIME     NOT NULL COMMENT '结束',
  organizer_id BIGINT       NOT NULL COMMENT '组织者',
  dept_id      BIGINT       NULL COMMENT '主办部门',
  meeting_type VARCHAR(32)  NULL COMMENT '例会/专题会/评审会/培训/外部',
  status       TINYINT      NOT NULL DEFAULT 0 COMMENT '0待开 1进行中 2已结束 3已取消',
  minutes      TEXT         NULL COMMENT '会议纪要',
  resolution   VARCHAR(500) NULL COMMENT '会议决议',
  tenant_id    BIGINT       NOT NULL DEFAULT 0,
  create_by    BIGINT       NULL,
  create_time  DATETIME     NULL,
  update_time  DATETIME     NULL,
  del_flag     TINYINT      NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_meeting_no (meeting_no),
  KEY idx_start (tenant_id, start_time),
  KEY idx_room (room_id, start_time),
  KEY idx_organizer (organizer_id)
) COMMENT='会议';

CREATE TABLE IF NOT EXISTS yc_meeting_attendee (
  id         BIGINT NOT NULL AUTO_INCREMENT,
  meeting_id BIGINT NOT NULL,
  user_id    BIGINT NOT NULL,
  role       VARCHAR(16) NOT NULL DEFAULT 'ATTEND' COMMENT 'HOST 主持 / ATTEND 参会 / RECORD 记录',
  joined     TINYINT NOT NULL DEFAULT 0 COMMENT '1 已确认',
  PRIMARY KEY (id),
  UNIQUE KEY uk_meeting_user (meeting_id, user_id),
  KEY idx_user (user_id)
) COMMENT='会议参会人';

-- 预置会议室
INSERT IGNORE INTO yc_meeting_room (id, room_name, location, capacity, equipment, status, tenant_id, create_time) VALUES
(1, '第一会议室', '三楼东侧', 20, '投影、视频会议、白板', 1, 0, NOW()),
(2, '第二会议室', '三楼西侧', 12, '投影、白板', 1, 0, NOW()),
(3, '小会议室',   '二楼',     6,  '电视投屏', 1, 0, NOW());

-- 菜单
INSERT IGNORE INTO yc_sys_menu (id, parent_id, menu_name, path, component, perms, menu_type, visible, sort) VALUES
  (8200, 2000, '会议管理', 'meeting', 'oa/MeetingList', 'oa:meeting:list', 'C', 1, 3),
  (8201, 8200, '新建会议', '',        NULL,             'oa:meeting:add',  'F', 1, 1),
  (8202, 8200, '编辑纪要', '',        NULL,             'oa:meeting:edit', 'F', 1, 2),
  (8203, 8200, '取消会议', '',        NULL,             'oa:meeting:cancel','F',1, 3),
  (8204, 8200, '会议室管理', 'room',  'oa/MeetingRoom', 'oa:room:list',    'F', 1, 4);
