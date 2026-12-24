-- V20261224.09 生产订单交付计划、岗位快照及采购来源，依赖 V20261224.08。
-- 历史单据保留空值，不从当前系统用户推断旧单的业务员或跟单人。

ALTER TABLE trade_order
    ADD COLUMN ex_factory_date DATE NULL COMMENT '出厂日期' AFTER packing_remark,
    ADD COLUMN ship_date DATE NULL COMMENT '发货日期' AFTER ex_factory_date,
    ADD COLUMN extended_date DATE NULL COMMENT '延期交货日期' AFTER ship_date,
    ADD COLUMN cycle_days INT UNSIGNED NULL COMMENT '生产周期' AFTER extended_date,
    ADD COLUMN difficulty VARCHAR(100) NULL COMMENT '生产难度' AFTER cycle_days,
    ADD COLUMN priority VARCHAR(50) NULL COMMENT '优先级' AFTER difficulty,
    ADD COLUMN wave VARCHAR(100) NULL COMMENT '波段' AFTER priority,
    ADD COLUMN salesman_id BIGINT UNSIGNED NULL COMMENT '业务员' AFTER wave,
    ADD COLUMN merchandiser_id BIGINT UNSIGNED NULL COMMENT '生产跟单' AFTER salesman_id,
    ADD COLUMN online_order_no VARCHAR(120) NULL COMMENT '网购订单号' AFTER merchandiser_id,
    ADD COLUMN purchase_season VARCHAR(100) NULL COMMENT '采购季节' AFTER online_order_no,
    ADD COLUMN purchase_wave VARCHAR(100) NULL COMMENT '采购波段' AFTER purchase_season,
    ADD COLUMN salesman_name VARCHAR(160) NULL COMMENT '业务员姓名' AFTER purchase_wave,
    ADD COLUMN merchandiser_name VARCHAR(160) NULL COMMENT '生产跟单姓名' AFTER salesman_name;
