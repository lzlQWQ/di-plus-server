-- 面辅料申购单行建议供应商。前置为既有 trade_order_line。
-- 存量行留空，沿用单头供应商。不得直接重放，重复升级先查列定义。
-- 变更前备份原表。回退时先停写并保留新增行供应商数据，再按备份恢复。
-- 关联校验以生产订单为前置条件，沿用 idx_trade_source、idx_production_bom_line。
ALTER TABLE trade_order_line
    ADD COLUMN suggested_supplier_id BIGINT UNSIGNED NULL COMMENT '申购行建议供应商' AFTER item_id,
    ADD COLUMN cutting_plan_id BIGINT UNSIGNED NULL COMMENT '补料申购来源裁剪计划' AFTER suggested_supplier_id,
    ADD COLUMN cutting_plan_version INT UNSIGNED NULL COMMENT '补料申购来源裁剪计划版本' AFTER cutting_plan_id;
