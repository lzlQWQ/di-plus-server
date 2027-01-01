-- .49 主线完成并停写，核实库、严格模式及可恢复备份。执行前 cutting_crew 不得存在。
SELECT DATABASE() AS current_database, @@sql_mode AS sql_mode;
SELECT table_name,table_collation
FROM information_schema.tables
WHERE table_schema=DATABASE() AND table_name IN ('cutting_crew','cutting_plan','cutting_ticket','personnel_employee')
ORDER BY table_name;
SELECT table_name,column_name,column_type,is_nullable
FROM information_schema.columns
WHERE table_schema=DATABASE() AND (
 (table_name='cutting_plan' AND column_name IN ('id','cut_date','status','version','quantity','actual_qty')) OR
 (table_name='cutting_ticket' AND column_name IN ('id','plan_id','ticket_status','ticket_qty','version')) OR
 (table_name='personnel_employee' AND column_name IN ('id','department_id','hire_date','leave_date','deleted')))
ORDER BY table_name,ordinal_position;
-- 对比迁移前后相同汇总，不输出人员、工票号码、计划主键。
SELECT status,COUNT(*) AS plan_count,SUM(version) AS total_version,SUM(quantity) AS quantity_sum,
 COALESCE(SUM(actual_qty),0) AS actual_sum FROM cutting_plan GROUP BY status ORDER BY status;
SELECT ticket_status,COUNT(*) AS ticket_count,SUM(version) AS total_version,SUM(ticket_qty) AS ticket_sum
FROM cutting_ticket GROUP BY ticket_status ORDER BY ticket_status;
