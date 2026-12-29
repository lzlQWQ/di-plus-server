-- 依赖 V20261229.179。一次性补充同一销售出库单的合票来源，原单行继续使用 source_line_id。
ALTER TABLE finance_trade_fee
    ADD COLUMN invoice_line_ids json DEFAULT NULL COMMENT '合票涉及的全部销售出库行主键列表' AFTER source_line_id;
