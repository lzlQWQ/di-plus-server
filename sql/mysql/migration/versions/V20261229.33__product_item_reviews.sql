-- 依赖 V20261229.17。停写备份 product_item、product_item_material 及原有授权，两次 DDL 独立提交。
-- 历史行不推断审核结论。0 未审核，1 已审核。遇错停止并按备份恢复受影响的表及同版程序，禁止部分结构上线。
ALTER TABLE product_item
    ADD COLUMN volume DECIMAL(18,4) UNSIGNED NULL COMMENT '款号体积' AFTER remark,
    ADD COLUMN images_approved_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '款图已审核' AFTER volume,
    ADD COLUMN attachments_approved_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '技术附件已审核' AFTER images_approved_flag,
    ADD COLUMN parts_approved_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '套装组成已审核' AFTER attachments_approved_flag,
    ADD CONSTRAINT ck_product_item_images_review CHECK (images_approved_flag IN (0,1)),
    ADD CONSTRAINT ck_product_item_attachments_review CHECK (attachments_approved_flag IN (0,1)),
    ADD CONSTRAINT ck_product_item_parts_review CHECK (parts_approved_flag IN (0,1));
ALTER TABLE product_item_material
    ADD COLUMN alternate_color VARCHAR(160) NULL COMMENT '备选物料色号' AFTER confirmed_at,
    ADD COLUMN approved_by BIGINT(20) UNSIGNED NULL COMMENT '审核人员' AFTER alternate_color,
    ADD COLUMN approved_by_name VARCHAR(160) NULL COMMENT '审核时人员名称' AFTER approved_by,
    ADD COLUMN approved_at DATETIME(3) NULL COMMENT '用料审核时间，撤审后为空' AFTER approved_by_name;
