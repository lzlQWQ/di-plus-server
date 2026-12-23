-- 款色和款码扩展按款号保存快照，每列独立授权。旧明细不推断客户或包装尺寸。
ALTER TABLE product_item_color
    ADD COLUMN embroidery_color_code VARCHAR(50) NULL COMMENT '印绣花色号',
    ADD COLUMN embroidery_color_name VARCHAR(50) NULL COMMENT '印绣花色名';

ALTER TABLE product_item_size
    ADD COLUMN customer_code VARCHAR(50) NULL COMMENT '客户编码',
    ADD COLUMN customer_product_name VARCHAR(100) NULL COMMENT '客户产品名称',
    ADD COLUMN piece_length DECIMAL(10,4) UNSIGNED NULL COMMENT '单件长',
    ADD COLUMN piece_width DECIMAL(10,4) UNSIGNED NULL COMMENT '单件宽',
    ADD COLUMN piece_height DECIMAL(10,4) UNSIGNED NULL COMMENT '单件高',
    ADD COLUMN piece_volume DECIMAL(12,4) UNSIGNED NULL COMMENT '单件体积',
    ADD COLUMN net_weight DECIMAL(16,6) UNSIGNED NULL COMMENT '净重';
