-- V20261228.18 条码独立审核与子款规格。先备份 product_sku 并暂停写入，前置 V20261228.12。
-- 历史规格仍属空子款号，原条码及价格审批不变，未审码不追认。核对行数、条码和原价格审核状态。
-- 失败检查迁移记录和表结构，不盲目重放。回退先保全新增子款与审核数据，恢复应用及备份，不能直接缩回唯一键。
ALTER TABLE `product_sku`
    ADD COLUMN `sub_item_code` varchar(64) NOT NULL DEFAULT '' COMMENT '子款号，空串表示原款组合' AFTER `barcode`,
    ADD COLUMN `sub_item_name` varchar(128) DEFAULT NULL COMMENT '子款名' AFTER `sub_item_code`,
    ADD COLUMN `brand_item_code` varchar(64) DEFAULT NULL COMMENT '品牌款号' AFTER `sub_item_name`,
    ADD COLUMN `old_barcode` varchar(64) DEFAULT NULL COMMENT '原条码' AFTER `brand_item_code`,
    ADD COLUMN `external_barcode` varchar(64) DEFAULT NULL COMMENT '外部码' AFTER `old_barcode`,
    ADD COLUMN `barcode_approved_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '条码独立审核状态' AFTER `external_barcode`,
    ADD COLUMN `barcode_approver_id` bigint unsigned DEFAULT NULL COMMENT '条码审核人' AFTER `barcode_approved_flag`,
    ADD COLUMN `barcode_approve_time` datetime DEFAULT NULL COMMENT '条码审核时间' AFTER `barcode_approver_id`,
    DROP INDEX `uk_spec`,
    ADD UNIQUE INDEX `uk_spec` (`item_id`, `item_color_id`, `item_size_id`, `brand_scope`, `sub_item_code`),
    ADD CONSTRAINT `ck_product_sku_barcode_approval` CHECK (
        (`barcode_approved_flag` = 0 AND `barcode_approver_id` IS NULL AND `barcode_approve_time` IS NULL)
        OR (`barcode_approved_flag` = 1 AND `barcode_approver_id` IS NOT NULL AND `barcode_approve_time` IS NOT NULL)
    );

-- product_sku.barcode_approved_flag：0 未审码，1 已审码。
