-- 适用前提：六个新增列均不存在。先停写备份，校验失败保持停写并按备份恢复。
-- 应付异常费用单可选的原始单据与凭据图片。历史单据保持空值，不据此生成核销或账务流水。
ALTER TABLE `finance_document`
    ADD COLUMN `fabric_purchase_id` bigint(20) unsigned DEFAULT NULL COMMENT '面料采购单' AFTER `receipt_no`,
    ADD COLUMN `accessory_purchase_id` bigint(20) unsigned DEFAULT NULL COMMENT '辅料采购单' AFTER `fabric_purchase_id`,
    ADD COLUMN `process_id` bigint(20) unsigned DEFAULT NULL COMMENT '外协加工单' AFTER `accessory_purchase_id`,
    ADD COLUMN `process_in_id` bigint(20) unsigned DEFAULT NULL COMMENT '外协入库单' AFTER `process_id`,
    ADD COLUMN `image_file_id_1` bigint(20) unsigned DEFAULT NULL COMMENT '异常凭据图片一文件 ID' AFTER `process_in_id`,
    ADD COLUMN `image_file_id_2` bigint(20) unsigned DEFAULT NULL COMMENT '异常凭据图片二文件 ID' AFTER `image_file_id_1`,
    ADD CONSTRAINT `chk_finance_expense_sources` CHECK (
        `kind` = 'payableexpense' OR
        (`fabric_purchase_id` IS NULL AND `accessory_purchase_id` IS NULL
         AND `process_id` IS NULL AND `process_in_id` IS NULL
         AND `image_file_id_1` IS NULL AND `image_file_id_2` IS NULL)
    );
