-- 回滚：V20261216070000__oa_meeting
DELETE FROM yc_sys_menu WHERE id BETWEEN 8200 AND 8209;
DROP TABLE IF EXISTS yc_meeting_attendee;
DROP TABLE IF EXISTS yc_meeting;
DROP TABLE IF EXISTS yc_meeting_room;
