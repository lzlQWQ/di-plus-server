-- 依赖 V20261229.79。仅在 product_application 尚无 quote_id 时执行一次。
-- 原申请保持空关联。已有报价不按客户或款号回填。
ALTER TABLE product_application
    ADD COLUMN quote_id BIGINT UNSIGNED NULL COMMENT '本次送审生成的报价单' AFTER item_id,
    ADD UNIQUE KEY uk_application_quote (quote_id),
    ADD CONSTRAINT ck_application_quote CHECK (quote_id IS NULL OR item_id IS NOT NULL);
