-- 销售订单按明细预发单件码。只在 sales_order_line 尚无 pending_piece_codes 时执行一次。
-- 存量订单不回填，已分配给库存装箱的件码仍以 stock_packing_piece 为准。
ALTER TABLE sales_order_line
    ADD COLUMN pending_piece_codes json DEFAULT NULL COMMENT '按订单行预发且尚未分配装箱的单件码' AFTER close_transfer_ids;
