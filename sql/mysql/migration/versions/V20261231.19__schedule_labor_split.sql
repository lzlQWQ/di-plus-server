-- 生产排产。依赖 V20261231.18 以及 V20261229.77、V20261230.12 原工时和班组来源。
-- 先停写并备份，核对列名和约束名均未占用。整条 DDL 执行一次，历史记录的两项保持空值。
-- 99999 人每天 24 小时的上限为 2399976 人时，精度与原人均日工时一致。
ALTER TABLE supply_schedule_capacity
    ADD COLUMN regular_person_hours decimal(9,2) unsigned DEFAULT NULL COMMENT '班组刷新时的正班人时，未记录为空',
    ADD COLUMN extra_person_hours decimal(9,2) unsigned DEFAULT NULL COMMENT '班组刷新时的加班人时，未记录为空',
    ADD CONSTRAINT chk_schedule_hour_split CHECK (
        (regular_person_hours IS NULL AND extra_person_hours IS NULL)
        OR (regular_person_hours IS NOT NULL AND extra_person_hours IS NOT NULL
            AND source_capacity_id IS NOT NULL AND workers IS NOT NULL AND shift_hours IS NOT NULL
            AND regular_person_hours + extra_person_hours = workers * shift_hours)
    );
