-- 只读。停写期间在 .45 前后各执行一次，记录前三组结果。其余“异常”结果均应为空。
-- 1. 旧约束 chk_finance_origin 升级为 chk_finance_origin_v45，始终只有一项且 ENFORCED=YES。
SELECT t.constraint_name,t.enforced,c.check_clause
FROM information_schema.table_constraints t
JOIN information_schema.check_constraints c
  ON c.constraint_schema=t.constraint_schema AND c.constraint_name=t.constraint_name
WHERE t.table_schema=DATABASE() AND t.table_name='finance_line'
  AND t.constraint_name IN ('chk_finance_origin','chk_finance_origin_v45');

-- 2. 三个现有业务索引。3. 纯结构变更前后，行数和合计应一致。演示数据单独执行后再核对末组。
SELECT table_name,index_name,GROUP_CONCAT(column_name ORDER BY seq_in_index) AS index_columns
FROM information_schema.statistics WHERE table_schema=DATABASE()
AND (table_name,index_name) IN (('finance_line','idx_finance_origin'),
    ('finance_match','idx_finance_match_source'),('finance_match','idx_finance_match_target'))
GROUP BY table_name,index_name;
SELECT 'finance_document' AS table_name,COUNT(*) AS rows_total,SUM(total_amount) AS total FROM finance_document
UNION ALL SELECT 'finance_line',COUNT(*),SUM(amount) FROM finance_line
UNION ALL SELECT 'finance_entry',COUNT(*),SUM(amount) FROM finance_entry
UNION ALL SELECT 'finance_match',COUNT(*),SUM(amount) FROM finance_match;

-- 异常：预付行和来源不匹配，或同一来源的草稿、已审和已过账合计超限。采购引用已关闭来源时保留历史。
WITH active_lines AS (
    SELECT l.source_type,l.source_id,l.amount,d.partner_type,d.partner_id,d.currency_code,d.currency_id,
           SUM(l.amount) OVER (PARTITION BY l.source_type,l.source_id) AS occupied
    FROM finance_document d JOIN finance_line l ON l.document_id=d.id AND l.deleted=0
    WHERE d.deleted=0 AND d.kind='prepayment' AND d.status IN ('DRAFT','APPROVED','POSTED')
)
SELECT a.source_type,a.source_id,a.occupied,COALESCE(t.total_amount,c.total_amount) AS source_total
FROM active_lines a
LEFT JOIN trade_order t ON t.id=a.source_id AND t.kind=a.source_type
    AND t.kind IN ('FABRIC_PURCHASE','ACCESSORY_PURCHASE') AND t.deleted=0
    AND t.status IN ('APPROVED','FINANCED','CLOSED')
LEFT JOIN cooperation_document c ON c.id=a.source_id AND c.kind=LOWER(a.source_type)
    AND a.source_type IN ('PROCESS','BUY','MATERIAL') AND c.deleted=0 AND c.status='APPROVED'
LEFT JOIN basic_currency b ON b.id=t.currency_id
LEFT JOIN basic_currency f ON f.id=a.currency_id
WHERE a.amount<=0 OR COALESCE(t.total_amount,c.total_amount,0)<a.occupied
   OR a.partner_type<>IF(a.source_type IN ('PROCESS','MATERIAL'),'FACTORY','SUPPLIER')
   OR NOT (a.partner_id <=> COALESCE(t.party_id,IF(c.kind='buy',c.supplier_id,c.factory_id)))
   OR NOT (a.currency_code <=> f.code) OR (t.currency_id IS NULL AND f.base_flag<>1)
   OR (t.currency_id IS NOT NULL AND (NOT (a.currency_code <=> b.code)
       OR b.base_flag<>f.base_flag OR NOT (b.standard_id <=> f.standard_id)));

-- 异常：原币、本币与行合计不一致，预付过账未扣应付、冲销未原额恢复或出现重复流水。
WITH advance_lines AS (
    SELECT document_id,SUM(amount) AS total FROM finance_line WHERE deleted=0 GROUP BY document_id
), events AS (
    SELECT document_id,COUNT(*) AS n,
        SUM(IF(event_type='POSTED',amount,0)) AS posted,
        SUM(IF(event_type='POSTED',base_amount,0)) AS base_posted,
        SUM(IF(event_type='REVERSED',amount,0)) AS reversed_amount,
        SUM(IF(event_type='REVERSED',base_amount,0)) AS base_reversed
    FROM finance_entry GROUP BY document_id
)
SELECT d.number,d.status,d.total_amount,l.total,e.posted,e.reversed_amount
FROM finance_document d LEFT JOIN advance_lines l ON l.document_id=d.id LEFT JOIN events e ON e.document_id=d.id
WHERE d.kind='prepayment' AND d.deleted=0 AND (
    d.total_amount<=0 OR NOT (d.total_amount <=> l.total) OR d.base_amount<>ROUND(d.total_amount*d.exchange_rate,2)
    OR COALESCE(e.n,0)<>CASE d.status WHEN 'POSTED' THEN 1 WHEN 'REVERSED' THEN 2 ELSE 0 END
    OR (d.status IN ('POSTED','REVERSED') AND (e.posted<>-d.total_amount OR e.base_posted<>-d.base_amount))
    OR (d.status='REVERSED' AND (e.reversed_amount<>d.total_amount OR e.base_reversed<>d.base_amount))
);

-- 异常：预付款核销草稿及确认占用超过原单限额，或双方未过账、对象币种不一致、对账未结算。
WITH used AS (
    SELECT source_id,target_id,amount,SUM(amount) OVER (PARTITION BY source_id) AS occupied
    FROM finance_match WHERE status IN ('DRAFT','CONFIRMED')
)
SELECT s.number,m.occupied,s.total_amount FROM used m JOIN finance_document s ON s.id=m.source_id
LEFT JOIN finance_document t ON t.id=m.target_id
WHERE s.kind='prepayment' AND (
    m.amount<=0 OR m.occupied>s.total_amount OR s.deleted<>0 OR s.status<>'POSTED'
    OR t.id IS NULL OR t.deleted<>0 OR t.status<>'POSTED' OR t.total_amount<=0 OR t.partner_type<>s.partner_type
    OR t.partner_id<>s.partner_id OR t.currency_code<>s.currency_code
    OR t.kind NOT IN ('payableopening','payableadjust','payablestatement')
    OR (t.kind='payablestatement' AND t.settled<>1)
);

-- 异常：同一应付单上的预付核销与普通付款合计超限。正向费用仅确认后放大目标额度，转单和直接付款共占费用原额。
WITH claims AS (
    SELECT l.source_id AS bill,l.amount FROM finance_document d JOIN finance_line l ON l.document_id=d.id
    WHERE d.kind='payout' AND d.deleted=0 AND l.deleted=0 AND d.status IN ('DRAFT','APPROVED','POSTED')
      AND l.source_type IN ('payableopening','payableadjust','payablestatement','payableexpense')
    UNION ALL
    SELECT m.target_id,CASE WHEN s.kind='payableexpense' AND s.total_amount>0
               THEN IF(m.status='CONFIRMED',-m.amount,0) ELSE m.amount END
    FROM finance_match m JOIN finance_document s ON s.id=m.source_id
    WHERE m.status IN ('DRAFT','CONFIRMED') AND s.kind IN ('prepayment','payableexpense')
    UNION ALL
    SELECT m.source_id,m.amount FROM finance_match m JOIN finance_document s ON s.id=m.source_id
    WHERE m.status IN ('DRAFT','CONFIRMED') AND s.kind='payableexpense'
)
SELECT d.number,d.total_amount,SUM(c.amount) AS occupied FROM claims c JOIN finance_document d ON d.id=c.bill
GROUP BY d.id,d.number,d.total_amount HAVING SUM(c.amount)>ABS(d.total_amount);

-- 演示单：首轮仅新增 DRAFT 和明细，无入账事件。业务操作后核对实际状态，不重置审批或冲销。
SELECT d.number,d.status,l.source_type,l.amount,d.total_amount,
       (SELECT COUNT(*) FROM finance_entry e WHERE e.document_id=d.id) AS event_count,
       (SELECT COALESCE(SUM(m.amount),0) FROM finance_match m
        WHERE m.source_id=d.id AND m.status IN ('DRAFT','CONFIRMED')) AS occupied
FROM finance_document d JOIN finance_line l ON l.document_id=d.id AND l.deleted=0
WHERE d.id IN (862812450000001,862812450000002) AND d.kind='prepayment'
ORDER BY d.id,l.seq;
