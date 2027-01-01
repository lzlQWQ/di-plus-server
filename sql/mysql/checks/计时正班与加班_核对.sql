-- 同一停写窗口内先审查当前库、已完成版本及恢复点。DDL 执行前 26 列、五个 CHECK，执行后 28 列、六个 CHECK。
SELECT DATABASE() AS current_database, @@sql_mode AS sql_mode;
SELECT ordinal_position,column_name,column_type,is_nullable,column_default
FROM information_schema.columns
WHERE table_schema=DATABASE() AND table_name='workpay_hours' ORDER BY ordinal_position;
SELECT t.constraint_name,t.enforced,c.check_clause
FROM information_schema.table_constraints t JOIN information_schema.check_constraints c
 ON c.constraint_schema=t.constraint_schema AND c.constraint_name=t.constraint_name
WHERE t.table_schema=DATABASE() AND t.table_name='workpay_hours' AND t.constraint_type='CHECK'
ORDER BY t.constraint_name;
-- 对照原有计时工单、工资关系与总量，前后均保留原值；不输出人员、单价或业务主键。
SELECT COUNT(*) AS hour_rows,COALESCE(SUM(hours),0) AS saved_hours,COALESCE(SUM(version),0) AS version_total
FROM workpay_hours;
SELECT COUNT(*) AS transfer_rows,COUNT(active_source_id) AS active_sources,COALESCE(SUM(quantity),0) AS settled_hours
FROM workpay_item WHERE kind='TIMED';
