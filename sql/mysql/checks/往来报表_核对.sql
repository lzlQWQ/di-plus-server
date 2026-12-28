-- 只读。本脚本按库内完整数据核对，实际页面还会按操作者的授权过滤。
-- 1. 财务主单与过账、冲销流水核对，异常数量均应为零。只取汇总数，不显示真实单据或财务金额。
-- 先按单独立聚合，避免科目、核销、收付拆分等多对多关联放大笔数。
WITH entries AS (
    SELECT document_id, COUNT(*) AS n, SUM(event_type='POSTED') AS posts, SUM(event_type='REVERSED') AS reversals,
           SUM(IF(event_type='POSTED',amount,0)) AS posted, SUM(IF(event_type='POSTED',base_amount,0)) AS base_posted,
           SUM(amount) AS net, SUM(base_amount) AS base_net,
           MIN(IF(event_type='POSTED',create_time,NULL)) AS first_post,
           MIN(IF(event_type='REVERSED',create_time,NULL)) AS first_reverse
    FROM finance_entry GROUP BY document_id
), docs AS (
    SELECT d.id,d.status,
           IF(d.kind IN ('advance','prepayment','receipt','payout'),-1,1) * d.total_amount AS expected,
           IF(d.kind IN ('advance','prepayment','receipt','payout'),-1,1) * d.base_amount AS base_expected
    FROM finance_document d WHERE d.deleted=0
)
SELECT COUNT(*) AS invalid_documents
FROM docs d LEFT JOIN entries e ON e.document_id=d.id
WHERE (d.status NOT IN ('POSTED','REVERSED') AND e.n IS NOT NULL)
   OR (d.status IN ('POSTED','REVERSED') AND (
       e.n IS NULL OR e.n<>IF(d.status='REVERSED',2,1) OR e.posts<>1 OR e.reversals<>(d.status='REVERSED')
       OR e.posted<>d.expected OR e.base_posted<>d.base_expected
       OR (d.status='REVERSED' AND (e.net<>0 OR e.base_net<>0 OR e.first_reverse<e.first_post))
   ));

SELECT COUNT(*) AS orphan_entries
FROM finance_entry e LEFT JOIN finance_document d ON d.id=e.document_id AND d.deleted=0
WHERE d.id IS NULL;

-- 2. 以下仅针对隔离库 demo-ledger.sql。四单、五行、五笔流水。P1 跨季冲销，P2 两行只计一笔。
WITH doc_lines AS (
    SELECT document_id,COUNT(*) AS n,SUM(amount) AS total
    FROM finance_line WHERE deleted=0 GROUP BY document_id
), doc_events AS (
    SELECT document_id,COUNT(*) AS n,SUM(amount) AS net
    FROM finance_entry GROUP BY document_id
)
SELECT d.number,d.status,d.total_amount,l.n AS line_count,l.total AS line_total,e.n AS entry_count,e.net
FROM finance_document d
LEFT JOIN doc_lines l ON l.document_id=d.id
LEFT JOIN doc_events e ON e.document_id=d.id
WHERE d.deleted=0 AND d.number IN ('DEMO-LDG-P1','DEMO-LDG-P2','DEMO-LDG-R1','DEMO-LDG-R2')
ORDER BY d.number;

-- 3. 仅查看示例对 2026 年第四季度的贡献，独立核对方向及截止日。其他往来不计入下述期末。
-- SUPPLIER 期初 120、增加 210、减少 120、期末 210，期内 2 笔。
-- CUSTOMER 期初 300、增加 0、减少 80、期末 220，期内 1 笔。
WITH movements AS (
    SELECT d.partner_type,d.partner_id,d.currency_code,e.amount,e.base_amount,e.create_time>='2026-10-01' AS current_q
    FROM finance_entry e JOIN finance_document d ON d.id=e.document_id AND d.deleted=0
    WHERE d.number IN ('DEMO-LDG-P1','DEMO-LDG-P2','DEMO-LDG-R1','DEMO-LDG-R2')
      AND e.create_time<'2027-01-01'
)
SELECT partner_type,currency_code,SUM(IF(current_q,0,amount)) AS opening_amount,
       SUM(IF(current_q AND amount>0,amount,0)) AS increase_amount,
       SUM(IF(current_q AND amount<0,-amount,0)) AS decrease_amount,
       SUM(amount) AS closing_amount,SUM(base_amount) AS base_closing_amount,SUM(current_q) AS event_count
FROM movements
GROUP BY partner_type,partner_id,currency_code
ORDER BY partner_type,partner_id,currency_code;
