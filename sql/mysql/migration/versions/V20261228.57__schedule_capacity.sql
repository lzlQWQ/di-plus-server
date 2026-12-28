-- 生产管理 · 排产锁定和产线日容量。先停写、备份并确认目标表和新列均未创建。
-- 沿用 supply_record 原生产排产、idx_supply_capacity 和加工厂生产线，不回填旧排产日期或产能。
-- 两条 DDL 各自提交。中断后先核对实际结构，按备份恢复，禁止直接重放。无样例或授权。
ALTER TABLE supply_record
    ADD COLUMN schedule_locked tinyint unsigned NOT NULL DEFAULT 0 COMMENT '排产锁定标记' AFTER capacity,
    ADD CONSTRAINT chk_supply_schedule_locked CHECK (
        schedule_locked=0 OR (schedule_locked=1 AND kind='Schedule')
    );
-- schedule_locked 0 未锁定，1 已锁定，仅生产排产允许锁定。

CREATE TABLE supply_schedule_capacity (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    factory_id bigint(20) unsigned NOT NULL COMMENT '加工厂主键',
    line_id bigint(20) unsigned NOT NULL COMMENT '加工厂生产线主键',
    biz_date date NOT NULL COMMENT '产能日期',
    capacity decimal(36,10) unsigned NOT NULL COMMENT '当日产能',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_schedule_line_day (line_id,biz_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产管理·生产线日容量';
