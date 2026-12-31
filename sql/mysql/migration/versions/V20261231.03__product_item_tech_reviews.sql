-- 依赖 V20261229.33 和 V20261231.02。核实两列及同名约束均不存在后执行一次。
-- ALTER TABLE 隐式提交。停写并备份款号主档，历史尺寸表和工艺说明不追认为已审。
ALTER TABLE product_item
    ADD COLUMN measurements_approved_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '尺寸表已审核' AFTER attachments_approved_flag,
    ADD COLUMN crafts_approved_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '工艺说明已审核' AFTER measurements_approved_flag,
    ADD CONSTRAINT ck_product_item_measurements_review CHECK (measurements_approved_flag IN (0,1)),
    ADD CONSTRAINT ck_product_item_crafts_review CHECK (crafts_approved_flag IN (0,1));
-- 两项标记分别取 0 未审核、1 已审核。二次工艺及独立技术分组沿用各自规则。
