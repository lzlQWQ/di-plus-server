-- 生产订单成品预留。新增表，保留所有历史订单。先升级再启用预留、批次及成品额度查询。
-- 重跑应报表已存在并停止。回退前须先逐笔释放在用预留，保留表和审计记录。
CREATE TABLE trade_finished_hold (
    id bigint(20) unsigned NOT NULL COMMENT '成品预留记录主键',
    order_id bigint(20) unsigned NOT NULL COMMENT '生产订单主键',
    line_id bigint(20) unsigned NOT NULL COMMENT '生产订单配码行主键',
    lot_id bigint(20) unsigned NOT NULL COMMENT '入库批次主键',
    quantity decimal(18,0) unsigned NOT NULL COMMENT '预留件数',
    released tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否已释放',
    order_version int unsigned NOT NULL COMMENT '预留前订单版本',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '预留记录版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_finished_hold_order (order_id,order_version),
    KEY idx_finished_hold_lot (lot_id,released),
    KEY idx_finished_hold_line (line_id,released),
    CONSTRAINT chk_trade_finished_hold CHECK (quantity > 0 AND released IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='订单管理-生产订单成品预留';
-- released 取值为 0 占用、1 释放，释放保留原始数量和批次。
