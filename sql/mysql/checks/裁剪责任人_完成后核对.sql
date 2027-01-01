-- 仅在确认 .50 已完成后使用。恢复写入前应有 9 个字段、主键及 3 个二级索引、2 个有效约束，关联数为 0。
SELECT ordinal_position,column_name,column_type,is_nullable,column_default
FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='cutting_crew'
ORDER BY ordinal_position;
SELECT index_name,column_name,non_unique,seq_in_index FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name='cutting_crew' ORDER BY index_name,seq_in_index;
SELECT t.constraint_name,t.enforced,c.check_clause
FROM information_schema.table_constraints t JOIN information_schema.check_constraints c
 ON c.constraint_schema=t.constraint_schema AND c.constraint_name=t.constraint_name
WHERE t.table_schema=DATABASE() AND t.table_name='cutting_crew' AND t.constraint_type='CHECK'
ORDER BY t.constraint_name;
-- 恢复写入前新表为空。实办后只检查仍可追溯的主键和顺序，不反写历史在职状态或工资。
SELECT COUNT(*) AS crew_rows,COUNT(CASE WHEN p.id IS NULL OR e.id IS NULL OR c.seq=0
 OR c.duty NOT IN ('LOOSEN','SPREAD','CUT','BIND') THEN 1 END) AS invalid_rows
FROM cutting_crew c LEFT JOIN cutting_plan p ON p.id=c.plan_id
LEFT JOIN personnel_employee e ON e.id=c.employee_id AND e.deleted=0;
SELECT COUNT(*) AS invalid_groups FROM (
 SELECT plan_id,duty FROM cutting_crew GROUP BY plan_id,duty
 HAVING MIN(seq)<>1 OR MAX(seq)<>COUNT(*) OR COUNT(DISTINCT employee_id)<>COUNT(*)
) AS grouped;
