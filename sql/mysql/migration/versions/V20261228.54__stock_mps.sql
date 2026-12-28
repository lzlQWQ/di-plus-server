-- 依赖 .51 报工及 .52 外协制单来源。只增加可空列，历史数据不按款号、批号或时间推断。
-- 单据明细沿用 idx_stock_lines 和 idx_stock_lot，库存来源反查不新增第六个索引。
ALTER TABLE stock_line
    ADD COLUMN mps_line_id bigint(20) unsigned NULL COMMENT '成品来源制单配码行' AFTER progress_id;
