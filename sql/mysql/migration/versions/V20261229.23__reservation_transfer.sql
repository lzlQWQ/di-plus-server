-- 依赖 V20261228.97。先停写备份，DDL 失败时核对字段与约束后按备份恢复，不可重放。
-- 同仓预留转拨沿用原库存调拨单，单据与目标库存抵扣单共用主键，主键约束保证一对一。
-- 普通和智能跨仓调拨均保持 NULL。已有调拨不推算订单归属。
ALTER TABLE stock_document
    ADD COLUMN reservation_hold_id bigint(20) unsigned NULL COMMENT '同仓转拨目标库存抵扣单主键' AFTER notice_allot_id,
    ADD CONSTRAINT chk_stock_reservation_hold CHECK (reservation_hold_id IS NULL OR
        (id = reservation_hold_id AND kind = 'transfer' AND notice_allot_id IS NULL
            AND target_warehouse_id IS NOT NULL AND warehouse_id = target_warehouse_id));
