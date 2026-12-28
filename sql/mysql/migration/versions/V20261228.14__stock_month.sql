-- 成品库存月结，依赖仓库、库存单据、外协和供货流水。每仓每月仅一条记录，反月结保留原行以检测旧请求。
-- 期间数量由不可变过账流水重算。升级前备份，执行后核验唯一索引与空表。中断时核实表结构，勿重复执行。
CREATE TABLE stock_month (
    id bigint(20) unsigned NOT NULL COMMENT '月结记录主键',
    warehouse_id bigint(20) unsigned NOT NULL COMMENT '实际仓库',
    period_start date NOT NULL COMMENT '结算月份的第一天',
    closed tinyint unsigned NOT NULL COMMENT '是否已月结',
    version int unsigned NOT NULL DEFAULT 1 COMMENT '状态版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_stock_month (warehouse_id, period_start),
    CONSTRAINT ck_stock_month_period CHECK (DAYOFMONTH(period_start) = 1),
    CONSTRAINT ck_stock_month_closed CHECK (closed IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='库存管理·成品按仓月结与反月结状态';
