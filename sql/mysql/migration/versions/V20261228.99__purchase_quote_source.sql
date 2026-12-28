-- 停写后备份 sample_document，失败恢复本次备份，不直接重跑。历史报价仍按款号匹配，不根据备注猜测订单。
ALTER TABLE sample_document
    ADD COLUMN production_order_id bigint unsigned NULL COMMENT '转报价来源生产订单' AFTER style_id,
    ADD CONSTRAINT chk_sample_quote_production CHECK (production_order_id IS NULL OR (kind = 'quote' AND production_order_id > 0));
