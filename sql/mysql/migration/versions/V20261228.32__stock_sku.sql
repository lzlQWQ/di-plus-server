-- 先备份并停写，需 V20261228.10 的来源索引。保留旧批次未知规格，不从色码推断历史品牌或子款。
-- 仅适用于尚无下列列的库。两次 ALTER 分别提交，出错核对实际列和索引，不得重放已完成步骤。
-- 复用原三选一来源表达式索引，报工、销售订单和上下游库存行查占用时同时限定真实列，避免同号误匹配。
ALTER TABLE stock_line
    ADD COLUMN sku_id bigint unsigned NULL COMMENT '成品规格主键' AFTER style_id,
    ADD COLUMN sales_line_id bigint unsigned NULL COMMENT '销售订单直接来源明细主键' AFTER source_line_id,
    ADD CONSTRAINT ck_stock_sku CHECK (sku_id IS NULL OR style_id IS NOT NULL),
    ADD CONSTRAINT ck_stock_sales_origin CHECK (sales_line_id IS NULL OR (progress_id IS NULL AND source_line_id IS NULL)),
    DROP INDEX idx_stock_source,
    ADD KEY idx_stock_source ((COALESCE(progress_id,source_line_id,sales_line_id)),deleted,document_id);

ALTER TABLE cooperation_line
    ADD COLUMN sku_id bigint unsigned NULL COMMENT '成品入库规格主键' AFTER style_id,
    ADD CONSTRAINT ck_cooperation_sku CHECK (sku_id IS NULL OR style_id IS NOT NULL);
-- 核对两表新列、三个检查约束和 idx_stock_source。旧行三列保持空值。恢复时整库回到同一备份点，保留后续业务另行核对。
