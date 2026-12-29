-- 依赖 V20261229.20 的销售明细关闭标记和既有配货跨仓调拨关联。
-- 先停写，确认新列不存在。只执行一次，历史明细不反推调拨来源。
ALTER TABLE sales_order_line
    ADD COLUMN close_transfer_ids JSON NULL COMMENT '关闭明细生成的成品调拨单主键集合' AFTER line_closed;
