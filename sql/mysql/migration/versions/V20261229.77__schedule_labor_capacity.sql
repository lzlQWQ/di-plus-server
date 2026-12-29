-- 依赖 V20261228.57。停写并备份后执行一次。保留旧日产能，历史直接填写的容量不推断工时。
ALTER TABLE supply_schedule_capacity
    ADD COLUMN workers int unsigned DEFAULT NULL COMMENT '排班人数' AFTER capacity,
    ADD COLUMN shift_hours decimal(4,2) unsigned DEFAULT NULL COMMENT '人均日工作小时' AFTER workers,
    ADD COLUMN minutes_per_piece decimal(10,4) unsigned DEFAULT NULL COMMENT '单件标准工时分钟' AFTER shift_hours,
    ADD CONSTRAINT chk_schedule_labor CHECK (
        (workers IS NULL AND shift_hours IS NULL AND minutes_per_piece IS NULL)
        OR (workers IS NOT NULL AND workers <= 99999
            AND shift_hours IS NOT NULL AND shift_hours <= 24
            AND minutes_per_piece IS NOT NULL AND minutes_per_piece > 0
            AND capacity = FLOOR(capacity)
            AND capacity * minutes_per_piece <= workers * shift_hours * 60
            AND (capacity + 1) * minutes_per_piece > workers * shift_hours * 60)
    );
