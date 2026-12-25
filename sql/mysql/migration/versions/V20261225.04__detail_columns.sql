-- 单头值沿用 0。非零键来自已经核验归属的业务明细，字段码在同一资源内唯一。
ALTER TABLE support_page_value
    ADD COLUMN row_id bigint unsigned NOT NULL DEFAULT 0 COMMENT '明细主键，0 表示单头' AFTER record_id,
    DROP INDEX uk_page_position,
    ADD UNIQUE KEY uk_page_position(resource_code,record_id,field_code,row_id,position_no);
