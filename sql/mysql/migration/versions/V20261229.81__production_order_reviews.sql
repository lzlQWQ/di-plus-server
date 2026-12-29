-- 停写并备份 trade_order、trade_order_ratio_plan 和 trade_order_milestone。
-- 只追加可空列，不推断历史订单审核状态，不改变既有数量。恢复时停写并恢复备份及对应代码。
ALTER TABLE trade_order ADD COLUMN production_reviews JSON NULL COMMENT '生产订单已提交下发及分区审核标记' AFTER material_confirmed_rows;
ALTER TABLE trade_order_ratio_plan
    ADD COLUMN box_count INT UNSIGNED NULL COMMENT '箱数，未指定按一箱处理' AFTER pack_count,
    ADD COLUMN loose_qty INT UNSIGNED NULL COMMENT '本色本码散件数，不参与整箱乘算' AFTER box_count,
    ADD CONSTRAINT chk_production_box_count CHECK (box_count IS NULL OR box_count >= 0),
    ADD CONSTRAINT chk_production_loose_qty CHECK (loose_qty IS NULL OR loose_qty >= 0);
ALTER TABLE trade_order_milestone
    ADD COLUMN work_minutes INT UNSIGNED NULL COMMENT '生产节点单件标准工时，分钟' AFTER actual_date,
    ADD CONSTRAINT chk_production_work_minutes CHECK (work_minutes IS NULL OR work_minutes >= 0);
