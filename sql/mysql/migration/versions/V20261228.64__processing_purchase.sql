-- 物料加工用料转采购。原有独立采购、申购和生产订单的来源保持空值。
-- 申购与加工来源互斥。保留原索引左前缀，加工用料查询固定限定申购来源为空。
-- 同条 ALTER 替换索引，可能重建索引并短时等待元数据锁，大表建议低峰执行。
ALTER TABLE trade_order_line
    ADD COLUMN processing_line_id BIGINT UNSIGNED NULL COMMENT '物料加工耗用原料行，关联 cooperation_line.id' AFTER requisition_line_id,
    DROP INDEX idx_req_line,
    ADD INDEX idx_req_line (requisition_line_id, deleted, processing_line_id);
