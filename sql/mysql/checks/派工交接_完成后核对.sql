-- 仅在确认 .49 已完成后使用。恢复写入前应有 9 个字段、主键及 2 个二级索引、2 个有效约束，关联数为 0。
SELECT ordinal_position,column_name,column_type,is_nullable,column_default
FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='dispatch_handover'
ORDER BY ordinal_position;
SELECT index_name,column_name,non_unique,seq_in_index FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name='dispatch_handover' ORDER BY index_name,seq_in_index;
SELECT t.constraint_name,t.enforced,c.check_clause
FROM information_schema.table_constraints t JOIN information_schema.check_constraints c
 ON c.constraint_schema=t.constraint_schema AND c.constraint_name=t.constraint_name
WHERE t.table_schema=DATABASE() AND t.table_name='dispatch_handover' AND t.constraint_type='CHECK'
ORDER BY t.constraint_name;
-- 实办后关联数可增加，失配必须为 0。历史班组按交接时登记，不反查员工目前归属或要求当前仍启用。
SELECT COUNT(*) AS link_rows,COUNT(CASE WHEN d.id IS NULL OR d.status NOT IN ('PENDING','RECEIVED')
 OR d.receiver_id IS NULL OR d.sent_at IS NULL
 OR (h.send_team_id IS NOT NULL AND s.id IS NULL) OR (h.receive_team_id IS NOT NULL AND r.id IS NULL)
 OR (h.warehouse_id IS NOT NULL AND (w.id IS NULL OR w.parent_id IS NULL))
 OR (h.location_id IS NOT NULL AND b.id IS NULL)
 OR (h.send_team_id IS NULL AND h.receive_team_id IS NULL AND h.warehouse_id IS NULL)
 THEN 1 END) AS invalid_rows
FROM dispatch_handover h
LEFT JOIN dispatch_job d ON d.id=h.dispatch_id
LEFT JOIN personnel_team s ON s.id=h.send_team_id AND s.deleted=0
LEFT JOIN personnel_team r ON r.id=h.receive_team_id AND r.deleted=0
LEFT JOIN basic_warehouse w ON w.id=h.warehouse_id AND w.deleted=0
LEFT JOIN basic_location b ON b.id=h.location_id AND b.warehouse_id=w.id AND b.deleted=0;
