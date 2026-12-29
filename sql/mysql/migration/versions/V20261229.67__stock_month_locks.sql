-- 前置 V20261228.47。存量月结保留原封账状态和版本，锁月默认关闭。
-- 停写并备份后顺序执行一次。DDL 隐式提交，失败时核对列、约束及单例行再续跑未完成段，
-- 禁止重建已使用的关期行或重放整批。需回退时恢复同一备份与匹配的应用版本。
ALTER TABLE stock_month
    ADD COLUMN locked tinyint unsigned NOT NULL DEFAULT 0 COMMENT '已结期间是否锁月' AFTER closed,
    ADD CONSTRAINT ck_stock_month_locked CHECK (locked = 0 OR (locked = 1 AND closed = 1));

-- 与原送货单同一业务库的单例关期行。先建行再开放送货写入口，缺失时拒绝写入。
CREATE TABLE stock_delivery_month (
    id bigint unsigned NOT NULL COMMENT '送货关期行主键',
    first_period date DEFAULT NULL COMMENT '首次封账月首日',
    latest date DEFAULT NULL COMMENT '最后封账月首日',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '状态版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    CONSTRAINT ck_stock_delivery_month_id CHECK (id = 1),
    CONSTRAINT ck_stock_delivery_month_bounds CHECK (
      (first_period IS NULL AND latest IS NULL) OR
      (first_period IS NOT NULL AND latest IS NOT NULL AND first_period <= latest
       AND DAYOFMONTH(first_period) = 1 AND DAYOFMONTH(latest) = 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='库存管理·面辅料送货月结期间控制';

-- 主键固定为 1，作为本业务库内所有供应商送货单的共同关期锁。
START TRANSACTION;
INSERT INTO stock_delivery_month (id, create_time) VALUES (1, CURRENT_TIMESTAMP);
COMMIT;
