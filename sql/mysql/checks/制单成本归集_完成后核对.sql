-- .52 完成后只读。恢复写入前须有 12 列、主键和联合唯一键、3 个有效约束，归集事件 0 行。
SELECT ordinal_position,column_name,column_type,is_nullable,column_default
FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='mps_cost_closure'
ORDER BY ordinal_position;
SELECT index_name,column_name,non_unique,seq_in_index FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name='mps_cost_closure' ORDER BY index_name,seq_in_index;
SELECT t.constraint_name,t.enforced,c.check_clause
FROM information_schema.table_constraints t JOIN information_schema.check_constraints c
 ON c.constraint_schema=t.constraint_schema AND c.constraint_name=t.constraint_name
WHERE t.table_schema=DATABASE() AND t.table_name='mps_cost_closure' AND t.constraint_type='CHECK'
ORDER BY t.constraint_name;
-- 实办后仅校验采集、结案、解结状态顺序和不可变的原确认版本，不读取明细、金额或结案说明。
WITH audit_order AS (
 SELECT mps_id,revision,seq,state,
        LAG(state) OVER (PARTITION BY mps_id,revision ORDER BY seq) AS prior_state,
        ROW_NUMBER() OVER (PARTITION BY mps_id,revision ORDER BY seq) AS expected_seq
 FROM mps_cost_closure
)
SELECT COUNT(*) AS events,COUNT(CASE WHEN c.id IS NULL OR c.confirmed<>1 OR a.seq<>a.expected_seq
 OR (a.state='COLLECTED' AND a.prior_state='CLOSED')
 OR (a.state='CLOSED' AND COALESCE(a.prior_state,'')<>'COLLECTED')
 OR (a.state='REOPENED' AND COALESCE(a.prior_state,'')<>'CLOSED')
 THEN 1 END) AS invalid_events
FROM audit_order a LEFT JOIN mps_cost c ON c.mps_id=a.mps_id AND c.revision=a.revision;
