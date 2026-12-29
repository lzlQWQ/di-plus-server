-- 依赖 V20261224.05。生产订单英文颜色与款色、客户颜色独立维护，历史单据保留空值。
ALTER TABLE trade_order_line
    ADD COLUMN color_name_en VARCHAR(180) NULL COMMENT '生产订单英文颜色' AFTER customer_color;
