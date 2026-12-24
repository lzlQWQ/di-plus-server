-- V20261224.15，前置 .14。新采购关联按生产单版本、用料行和已选生产明细主键留存。
-- 历史单保持空键，不从单号和 PO 反推。验收：新单读回来源，旧单未改来源时照常保存。
-- 升级中断时检查迁移状态及列定义，按升级前备份恢复后再重试。
ALTER TABLE trade_order_line
    ADD COLUMN source_order_version INT UNSIGNED NULL COMMENT '取用时的生产订单版本' AFTER source_order_id,
    ADD COLUMN source_bom_id BIGINT UNSIGNED NULL COMMENT '来源生产订单用料行' AFTER source_order_version,
    ADD COLUMN source_line_ids JSON NULL COMMENT '本行取用的生产明细主键字符串数组' AFTER source_bom_id;
