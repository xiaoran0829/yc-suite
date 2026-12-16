-- Flyway 副本（勿手改）：源 = code/sql/migration/V20261217170000__tenant_columns.sql ；生成/校验：code/sql/flyway-sync.sh
-- 回滚：见 code/sql/rollback/
-- ============================================================
-- 多租户第 3 步：补租户列 + 复合唯一键
--   1) 23 张业务/关系/日志表补 tenant_id（存量默认 0 = 默认租户）
--   2) 22 张业务表的唯一键改为 (tenant_id, ...)，允许不同租户用同一编号/账号
--   平台共享表保持无 tenant_id（后续租户拦截器忽略清单）：
--     yc_app / yc_sys_menu / yc_sys_tenant / yc_sys_dict_type / yc_sys_dict_data /
--     yc_sys_config / flyway_schema_history
--   生成列 active_biz_key / running_key 已含 tenant_id，无需改动
-- ============================================================

SET NAMES utf8mb4;

ALTER TABLE `yc_ct_remind` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_erp_warehouse` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_forum_reply` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_meeting_attendee` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_mes_process` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_sys_role_dept` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_wf_record` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_sys_oper_log` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_erp_purchase_item` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_ct_item` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_archive_item` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_asset_change` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_supply_record` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_sys_attachment` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_erp_sales_item` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_oa_notice_read` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_sys_user_pref` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_fin_voucher_item` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_supervise_log` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_sys_user_role` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_crm_follow` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_sys_role_menu` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);
ALTER TABLE `yc_msg` ADD COLUMN `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID', ADD KEY `idx_tenant_id` (`tenant_id`);

ALTER TABLE `yc_archive` DROP INDEX `uk_archive_no`, ADD UNIQUE KEY `uk_tenant_archive_no` (`tenant_id`, `archive_no`);
ALTER TABLE `yc_asset` DROP INDEX `uk_asset_no`, ADD UNIQUE KEY `uk_tenant_asset_no` (`tenant_id`, `asset_no`);
ALTER TABLE `yc_ct_contract` DROP INDEX `uk_contract_no`, ADD UNIQUE KEY `uk_tenant_contract_no` (`tenant_id`, `contract_no`);
ALTER TABLE `yc_doc` DROP INDEX `uk_doc_no`, ADD UNIQUE KEY `uk_tenant_doc_no` (`tenant_id`, `doc_no`);
ALTER TABLE `yc_erp_material` DROP INDEX `uk_material_no`, ADD UNIQUE KEY `uk_tenant_material_no` (`tenant_id`, `material_no`);
ALTER TABLE `yc_erp_payment` DROP INDEX `uk_pay_no`, ADD UNIQUE KEY `uk_tenant_pay_no` (`tenant_id`, `pay_no`);
ALTER TABLE `yc_erp_purchase` DROP INDEX `uk_order_no`, ADD UNIQUE KEY `uk_tenant_purchase_order_no` (`tenant_id`, `order_no`);
ALTER TABLE `yc_erp_sales` DROP INDEX `uk_sales_no`, ADD UNIQUE KEY `uk_tenant_sales_no` (`tenant_id`, `order_no`);
ALTER TABLE `yc_erp_stock` DROP INDEX `uk_stock`, ADD UNIQUE KEY `uk_tenant_stock` (`tenant_id`, `material_id`, `warehouse_id`, `batch_no`);
ALTER TABLE `yc_fin_voucher` DROP INDEX `uk_voucher_no`, ADD UNIQUE KEY `uk_tenant_voucher_no` (`tenant_id`, `voucher_no`);
ALTER TABLE `yc_fin_voucher_item` DROP INDEX `uk_voucher_line`, ADD UNIQUE KEY `uk_tenant_voucher_line` (`tenant_id`, `voucher_id`, `line_no`);
ALTER TABLE `yc_meeting` DROP INDEX `uk_meeting_no`, ADD UNIQUE KEY `uk_tenant_meeting_no` (`tenant_id`, `meeting_no`);
ALTER TABLE `yc_meeting_attendee` DROP INDEX `uk_meeting_user`, ADD UNIQUE KEY `uk_tenant_meeting_user` (`tenant_id`, `meeting_id`, `user_id`);
ALTER TABLE `yc_mes_workorder` DROP INDEX `uk_wo_no`, ADD UNIQUE KEY `uk_tenant_wo_no` (`tenant_id`, `wo_no`);
ALTER TABLE `yc_oa_apply` DROP INDEX `uk_apply_no`, ADD UNIQUE KEY `uk_tenant_apply_no` (`tenant_id`, `apply_no`);
ALTER TABLE `yc_oa_notice_read` DROP INDEX `uk_notice_user`, ADD UNIQUE KEY `uk_tenant_notice_user` (`tenant_id`, `notice_id`, `user_id`);
ALTER TABLE `yc_supervise` DROP INDEX `uk_sp_no`, ADD UNIQUE KEY `uk_tenant_sp_no` (`tenant_id`, `sp_no`);
ALTER TABLE `yc_supply` DROP INDEX `uk_supply_no`, ADD UNIQUE KEY `uk_tenant_supply_no` (`tenant_id`, `supply_no`);
ALTER TABLE `yc_sys_role` DROP INDEX `uk_role_key`, ADD UNIQUE KEY `uk_tenant_role_key` (`tenant_id`, `role_key`);
ALTER TABLE `yc_sys_user` DROP INDEX `uk_username`, ADD UNIQUE KEY `uk_tenant_username` (`tenant_id`, `username`);
ALTER TABLE `yc_vehicle_apply` DROP INDEX `uk_apply_no`, ADD UNIQUE KEY `uk_tenant_vehicle_apply_no` (`tenant_id`, `apply_no`);
ALTER TABLE `yc_wf_def` DROP INDEX `uk_def_key_ver`, ADD UNIQUE KEY `uk_tenant_def_key_ver` (`tenant_id`, `def_key`, `version`);
