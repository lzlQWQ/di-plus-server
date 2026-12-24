-- 旧单保留生产单号文字，不反推来源、计划量或付款期数。
ALTER TABLE trade_order
    ADD COLUMN order_class VARCHAR(100) NULL COMMENT '订单类别',
    ADD COLUMN planned_offline_date DATE NULL COMMENT '最晚下线日期',
    ADD COLUMN size_unit VARCHAR(50) NULL COMMENT '尺寸单位',
    ADD COLUMN period_name VARCHAR(160) NULL COMMENT '生产周期方案',
    ADD COLUMN payment_stages VARCHAR(10) NULL COMMENT '付款期数';

ALTER TABLE trade_order_line
    MODIFY COLUMN po VARCHAR(500) NULL COMMENT '生产 PO 或采购 PO 组合',
    ADD COLUMN order_color_code VARCHAR(100) NULL COMMENT '成衣色号',
    ADD COLUMN order_color VARCHAR(180) NULL COMMENT '成衣颜色',
    ADD COLUMN order_size VARCHAR(100) NULL COMMENT '成衣尺码',
    ADD COLUMN order_qty DECIMAL(20,8) NULL COMMENT '订单数',
    ADD COLUMN single_qty DECIMAL(20,8) NULL COMMENT '单耗',
    ADD COLUMN planned_qty DECIMAL(20,8) NULL COMMENT '计划采购量',
    ADD COLUMN usage_unit VARCHAR(50) NULL COMMENT '用量单位',
    ADD COLUMN line_season VARCHAR(100) NULL COMMENT '季节',
    ADD COLUMN line_wave VARCHAR(100) NULL COMMENT '波段',
    ADD COLUMN supplier_color VARCHAR(180) NULL COMMENT '供应商颜色',
    ADD COLUMN purpose VARCHAR(160) NULL COMMENT '用途',
    ADD COLUMN min_qty DECIMAL(20,8) NULL COMMENT '起订量',
    ADD COLUMN price_type VARCHAR(100) NULL COMMENT '价格类型',
    ADD COLUMN mate_source VARCHAR(100) NULL COMMENT '物料来源',
    ADD COLUMN source_order_id BIGINT UNSIGNED NULL COMMENT '关联生产订单',
    ADD KEY idx_trade_source (source_order_id, deleted, order_id);
