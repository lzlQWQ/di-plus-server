-- 升级前停写并备份 trade_order 及迁移记录。失败时检查 DDL 状态，按同一备份恢复后再升级。
-- 历史生产单不补审。开关关闭时沿用原转单规则。
ALTER TABLE trade_order
    ADD COLUMN material_plan_approved TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '生产订单用料计划审核状态' AFTER approved_at,
    ADD CONSTRAINT chk_trade_order_plan_approved CHECK (material_plan_approved IN (0, 1));
-- material_plan_approved 为 0 表示未审核，1 表示已审核。
