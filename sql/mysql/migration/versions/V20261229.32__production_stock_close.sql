-- 生产订单收发达量结案及同步制单。前置 V20261228.92、V20261229.16，停写备份 trade_order 与 mps_order。
-- 旧单无自动结案归属，保留原状态。两段 DDL 分别提交，禁止盲目重放。失败核对结构并按备份和匹配代码恢复。
ALTER TABLE trade_order
    ADD COLUMN stock_close_kind VARCHAR(16) NULL COMMENT '成品达量结案的来源类型' AFTER status,
    ADD COLUMN stock_close_ratio DECIMAL(9,4) UNSIGNED NULL COMMENT '达量结案采用的比例百分数' AFTER stock_close_kind,
    ADD CONSTRAINT chk_trade_order_stock_close CHECK (
        (stock_close_kind IS NULL AND stock_close_ratio IS NULL)
        OR (stock_close_kind IS NOT NULL AND stock_close_ratio IS NOT NULL
            AND kind='PRODUCTION_ORDER' AND status='CLOSED'
            AND stock_close_kind IN ('selfin','processin','sale') AND stock_close_ratio > 0));
-- stock_close_kind 空表示非收发达量结案，selfin 自制入库、processin 整件外协入库、sale 销售出库。

ALTER TABLE mps_order
    ADD COLUMN closed_by_production TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否由生产订单同步结案' AFTER split_part_id,
    ADD CONSTRAINT chk_mps_order_close_origin CHECK (closed_by_production=0 OR (closed_by_production=1 AND status='CLOSED'));
-- closed_by_production 0 不随单撤销，1 仅随本生产订单撤销。检查旧订单标记均空、旧制单标记均 0。
