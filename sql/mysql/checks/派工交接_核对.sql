-- .48 完成后在停写窗口核对版本、当前库、严格模式和恢复点。执行 .49 前关联表必须不存在。
SELECT DATABASE() AS current_database, @@sql_mode AS sql_mode;
SELECT table_name,table_collation
FROM information_schema.tables
WHERE table_schema=DATABASE() AND table_name IN
 ('dispatch_handover','dispatch_job','personnel_employee','personnel_team','basic_warehouse','basic_location')
ORDER BY table_name;
-- 核实派工状态、员工所属班组、班组启停及生产属性、仓库与库位归属的真实列。
SELECT table_name,column_name,column_type,is_nullable
FROM information_schema.columns
WHERE table_schema=DATABASE() AND (
 (table_name='dispatch_job' AND column_name IN ('id','status','employee_id','receiver_id','version','sent_at','received_quantity')) OR
 (table_name='personnel_employee' AND column_name IN ('id','team_id','deleted')) OR
 (table_name='personnel_team' AND column_name IN ('id','production','disabled','deleted')) OR
 (table_name='basic_warehouse' AND column_name IN ('id','parent_id','enabled','deleted')) OR
 (table_name='basic_location' AND column_name IN ('id','warehouse_id','enabled','deleted')))
ORDER BY table_name,ordinal_position;
-- 对照前后总量，不输出人员、仓库、主键或单号。
SELECT status,COUNT(*) AS dispatch_count,SUM(version) AS total_version,COALESCE(SUM(received_quantity),0) AS received
FROM dispatch_job GROUP BY status ORDER BY status;
