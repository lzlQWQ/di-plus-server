-- .51 完成后停写并备份，核实目标库、严格模式及可恢复性。升级前新表须不存在，原表与列逐一核对。
SELECT DATABASE() AS db_name,@@session.sql_mode AS session_mode;
SELECT table_name,table_collation FROM information_schema.tables
WHERE table_schema=DATABASE() AND table_name IN ('mps_cost_closure','mps_order','mps_cost','mps_cost_share','mps_cost_share_project','workpay_sheet')
ORDER BY table_name;
SELECT table_name,column_name,column_type,is_nullable FROM information_schema.columns
WHERE table_schema=DATABASE() AND (
 (table_name='mps_order' AND column_name IN ('id','status','version','production_id','department_id','deleted')) OR
 (table_name='mps_cost' AND column_name IN ('id','mps_id','revision','confirmed','collected','result','fingerprint')) OR
 (table_name='mps_cost_share' AND column_name IN ('id','number','date','department_id','create_by','status','amount','version','wage_id','wage_version','wage_amount','active_wage')) OR
 (table_name='mps_cost_share_project' AND column_name IN ('id','share_id','mps_id','revision','cost','quantity','allocated','version')) OR
 (table_name='workpay_sheet' AND column_name IN ('id','month','amount','status','version','deleted')))
ORDER BY table_name,ordinal_position;
-- 升级前后比较原核算、分摊和工资占用。只返回汇总量，无单号、员工或金额。
SELECT confirmed,collected,COUNT(*) AS events,SUM(revision) AS revisions FROM mps_cost GROUP BY confirmed,collected ORDER BY confirmed,collected;
SELECT status,COUNT(*) AS document_count,SUM(version) AS revisions,COUNT(active_wage) AS wage_refs
FROM mps_cost_share GROUP BY status ORDER BY status;
SELECT COUNT(*) AS project_rows,COUNT(p.mps_id) AS mps_rows,
       COUNT(CASE WHEN s.id IS NULL OR (p.mps_id IS NOT NULL AND (c.id IS NULL OR c.confirmed<>1)) THEN 1 END) AS invalid_rows
FROM mps_cost_share_project p LEFT JOIN mps_cost_share s ON s.id=p.share_id
LEFT JOIN mps_cost c ON c.mps_id=p.mps_id AND c.revision=p.revision;
