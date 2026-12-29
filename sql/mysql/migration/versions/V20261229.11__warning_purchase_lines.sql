-- 执行前停写采购、备份并核对现存 line_id 唯一。失败后检查结构，恢复备份再执行。
-- 历史 id 沿用采购单主键，行主键来自原采购明细，均由现有业务单据生成。
-- 单行转单已保证每行唯一，原关联原位保留。同单同安全线只能出现一次。
ALTER TABLE stock_warning_purchase
    MODIFY COLUMN id BIGINT(20) UNSIGNED NOT NULL COMMENT '转出的采购单主键',
    MODIFY COLUMN line_id BIGINT(20) UNSIGNED NOT NULL COMMENT '关联主键，取转出采购明细主键',
    DROP PRIMARY KEY,
    ADD PRIMARY KEY (line_id),
    ADD UNIQUE KEY uk_warning_order_rule (id, safety_line_id);
