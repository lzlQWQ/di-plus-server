-- 仅核对结构和汇总。升级前后、回退后均可执行，不展示业务明细和人员信息。
-- 原四列始终存在。正班和加班两列在升级前均不存在，升级后均为允许空值、默认空值的 decimal(9,2) unsigned。
SELECT column_name, column_type, is_nullable, column_default
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'supply_schedule_capacity'
  AND column_name IN ('workers','shift_hours','minutes_per_piece','source_capacity_id',
                      'regular_person_hours','extra_person_hours')
ORDER BY ordinal_position;

-- 两个原检查约束和来源唯一索引应始终存在。新检查升级前无记录，升级后应强制执行。
SELECT constraint_name, constraint_type, enforced
FROM information_schema.table_constraints
WHERE table_schema = DATABASE() AND table_name = 'supply_schedule_capacity'
  AND constraint_name IN ('chk_schedule_labor','chk_schedule_capacity_source',
                          'uk_schedule_capacity_source','chk_schedule_hour_split')
ORDER BY constraint_name;

-- 停写时核对总数、来源数、总件数、总人时以及版本合计不变。
SELECT COUNT(*) AS line_days, COUNT(source_capacity_id) AS linked_days, COUNT(shift_hours) AS labor_days,
       SUM(capacity) AS total_capacity, SUM(workers * shift_hours) AS total_hours, SUM(version) AS version_sum
FROM supply_schedule_capacity;

-- 新检查约束的实际表达式。回退后应无结果。
SELECT cc.constraint_name, cc.check_clause
FROM information_schema.check_constraints cc
JOIN information_schema.table_constraints tc ON tc.constraint_schema = cc.constraint_schema
    AND tc.constraint_name = cc.constraint_name AND tc.constraint_type = 'CHECK'
WHERE tc.table_schema = DATABASE() AND tc.table_name = 'supply_schedule_capacity'
  AND cc.constraint_name = 'chk_schedule_hour_split';
