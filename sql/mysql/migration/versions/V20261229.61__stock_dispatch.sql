-- 依赖 V20261229.23。旧单不推断审价、财审及收货状态。跨仓调拨由来源配货单锁串行生成。
-- 停写并备份后按版本执行一次。DDL 异常先检查列和索引，禁止重复创建，按升级前备份恢复。
ALTER TABLE stock_document
    ADD COLUMN price_approved tinyint unsigned NOT NULL DEFAULT 0 COMMENT '销售出库已审价' AFTER reservation_hold_id,
    ADD COLUMN finance_approved tinyint unsigned NOT NULL DEFAULT 0 COMMENT '成品收发单已财审' AFTER price_approved,
    ADD COLUMN received tinyint unsigned NOT NULL DEFAULT 0 COMMENT '销售出库已确认收货' AFTER finance_approved,
    ADD COLUMN allocation_origin_id bigint(20) unsigned NULL COMMENT '跨仓调拨来源配货单' AFTER received,
    ADD COLUMN allocation_transfer_id bigint(20) unsigned NULL COMMENT '已关闭配货单关联的调拨单' AFTER allocation_origin_id,
    ADD CONSTRAINT chk_stock_allocation_transfer CHECK (allocation_transfer_id IS NULL OR
        (kind = 'allocate' AND status = 'CLOSED')),
    ADD CONSTRAINT chk_stock_allocation_origin CHECK (allocation_origin_id IS NULL OR
        (kind = 'transfer' AND notice_allot_id IS NULL AND reservation_hold_id IS NULL
        AND target_warehouse_id IS NOT NULL AND target_warehouse_id <> warehouse_id));
-- price_approved 0 未审价，1 已审价。finance_approved 0 未财审，1 已财审。received 0 未收货，1 已收货。
-- 原单单行外键仅容一笔有效调拨。正反向查询均通过 stock_document 主键完成，无新增索引。
-- 按库存单头查询已命中的明细，再逐行核对配货行和批次。复用原明细单头索引。
ALTER TABLE stock_line
    ADD COLUMN allocation_line_id bigint(20) unsigned NULL COMMENT '跨仓调拨来源配货行' AFTER source_line_id;
