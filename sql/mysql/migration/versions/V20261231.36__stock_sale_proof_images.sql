-- V20261231.36 销售出库多张凭图。按 .35 后主线先核列、约束、旧首图及可恢复备份。
-- 只新增可空附图列，不更新首图、不改历史单据和版本，不授权或补关联。DDL 隐式提交，禁止重放。
ALTER TABLE stock_document
    ADD COLUMN receipt_image_extras varchar(179) NULL
        COMMENT '销售出库附图文件主键，主图之外按顺序最多九张' AFTER receipt_image,
    ADD CONSTRAINT chk_stock_sale_proof_images CHECK (
        receipt_image_extras IS NULL OR (
            kind = 'sale' AND receipt_origin_id IS NULL AND receipt_image IS NOT NULL AND receipt_image > 0
            AND CHAR_LENGTH(receipt_image_extras) BETWEEN 1 AND 179
            AND LEFT(receipt_image_extras, 1) <> ',' AND RIGHT(receipt_image_extras, 1) <> ','
            AND LOCATE(',,', receipt_image_extras) = 0
            AND CHAR_LENGTH(receipt_image_extras) - CHAR_LENGTH(REPLACE(receipt_image_extras, ',', '')) <= 8
        )
    );
-- 原 receipt_image 始终保留第一张。附图仅由同一单据服务校验、去重、排序和按版本保存。
