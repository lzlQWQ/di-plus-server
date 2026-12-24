-- 生产订单调整。历史单据无申请，审核前原值保留。
ALTER TABLE trade_order
    ADD COLUMN adjustment_status VARCHAR(24) NULL COMMENT '调整状态',
    ADD COLUMN adjustment_reason VARCHAR(500) NULL COMMENT '调整原因',
    ADD COLUMN adjustment_reply VARCHAR(500) NULL COMMENT '驳回说明';
ALTER TABLE trade_order_line
    ADD COLUMN requested_po VARCHAR(120) NULL COMMENT '申请 PO',
    ADD COLUMN requested_quantity DECIMAL(20,8) NULL COMMENT '申请件数';
