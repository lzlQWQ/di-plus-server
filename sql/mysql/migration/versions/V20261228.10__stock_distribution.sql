-- V20261228.10 库存成品配货、销售承接及退货。依赖 .09，停写并备份后执行。
-- 两条 DDL 独立提交，部分成功时核验列、约束与索引，禁止直接重放。旧单不绑定新来源。
-- stock_document.kind 新增 factoryreject 成品次品退厂单、allocate 配货单、salereturn 客户退货单。
ALTER TABLE stock_document
  ADD COLUMN factory_id bigint(20) unsigned NULL COMMENT '次品退回的原加工厂' AFTER customer_id;

-- 报工与成品转单来源互斥。沿用一个来源索引，支持锁后批量核量、上游冲销拦截和已发配货扣抵。
ALTER TABLE stock_line
  ADD COLUMN source_line_id bigint(20) unsigned NULL COMMENT '销售承接的配货行或退货对应的原销售行' AFTER progress_id,
  ADD CONSTRAINT ck_stock_line_source CHECK (progress_id IS NULL OR source_line_id IS NULL),
  DROP INDEX idx_stock_progress,
  ADD KEY idx_stock_source ((COALESCE(progress_id, source_line_id)), deleted, document_id);
