-- ============================================================
-- 回滚 U20261012：撤销 OA 公告通知 + 申请单 + 相关字典
-- 对应迁移：sql/migration/V20261012__oa_notice_apply.sql
-- 顺序：先删子表/已读记录，再删主表，最后删字典。
-- 仅删除本迁移创建的对象与字典项，不动其它任何行。
-- ============================================================
USE yc_suite;

SET NAMES utf8mb4;

-- 1) 字典项（先删数据，再删类型）
DELETE FROM yc_sys_dict_data
 WHERE dict_type IN ('oa_apply_biz_type', 'oa_notice_type');

DELETE FROM yc_sys_dict_type
 WHERE dict_type IN ('oa_apply_biz_type', 'oa_notice_type');

-- 2) OA 表（子表在前）
DROP TABLE IF EXISTS yc_oa_notice_read;
DROP TABLE IF EXISTS yc_oa_notice;
DROP TABLE IF EXISTS yc_oa_apply;
