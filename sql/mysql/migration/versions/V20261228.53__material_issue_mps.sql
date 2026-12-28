-- 前置 20261228.52。按已关联的通知和转单主键恢复制单，不按款号、颜色或单号猜测。
-- 入账数量、流水、状态和历史版本均不改变。供料原有 idx_supply_plan 以生产单、BOM、款色码行检索。
ALTER TABLE supply_record
    ADD COLUMN mps_id bigint(20) unsigned NULL COMMENT '生产领补退料来源制单，关联 mps_order.id' AFTER style_line_id;

UPDATE supply_record s
JOIN notice_allocation a ON a.target_kind = 'Issue' AND a.target_id = s.id
JOIN notice_document d ON d.id = a.document_id AND d.source_type = 'plan' AND d.source_id = s.order_id AND d.deleted = 0
JOIN notice_line l ON l.id = a.line_id AND l.document_id = d.id AND l.bom_id = s.bom_id AND l.style_line_id = s.style_line_id
SET s.mps_id = d.mps_id
WHERE s.kind = 'Issue' AND s.deleted = 0 AND s.mps_id IS NULL AND d.mps_id IS NOT NULL;

UPDATE supply_record r
JOIN supply_record s ON s.id = r.source_id AND s.kind = 'Issue' AND s.deleted = 0
SET r.mps_id = s.mps_id
WHERE r.kind = 'Refund' AND r.deleted = 0 AND r.mps_id IS NULL AND s.mps_id IS NOT NULL;
