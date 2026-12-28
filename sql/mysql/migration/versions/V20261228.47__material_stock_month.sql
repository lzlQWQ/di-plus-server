-- V20261228.47，前置 V20261228.46。停写并备份后执行一次，旧服务不区分库存类别，升级后不得混跑。
-- 既有状态全部保留为成品，物料从首笔过账月份独立试算。唯一键同时覆盖同仓同类期间查询及最新封账检查。
-- 一次 ALTER 重建原唯一索引，可能等待元数据锁。失败后停写核对表结构与记录数，不盲目重放，按备份恢复。
ALTER TABLE stock_month
    ADD COLUMN stock_type varchar(16) NOT NULL DEFAULT 'finished' COMMENT '库存类别' AFTER warehouse_id,
    DROP INDEX uk_stock_month,
    ADD UNIQUE KEY uk_stock_month (warehouse_id, stock_type, period_start),
    ADD CONSTRAINT ck_stock_month_type CHECK (stock_type IN ('finished', 'material')),
    COMMENT = '库存管理·成品与物料按仓月结与反月结状态';
-- stock_type：finished 成品，material 物料（面料与辅料一起结账）。
