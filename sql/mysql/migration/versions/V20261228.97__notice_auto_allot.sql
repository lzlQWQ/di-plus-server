-- 依赖 .04 库存单据和 .44 领料通知单。先停写并备份，失败时核实字段状态，按备份恢复，禁止盲目重放。
-- 历史手工调拨保留空来源。按调入仓和有效状态复用 idx_stock_target，禁止通过来源键跨仓查询。
ALTER TABLE stock_document
    ADD COLUMN notice_allot_id bigint unsigned NULL COMMENT '智能调拨来源领料通知单主键' AFTER target_warehouse_id;
