-- 外协制单核对，仅 SELECT。复用 demo-mps-cost.sql 的已审制单，或 demo-mps.sql 的制单审核后办理。
-- 下达行、加工草稿及后续状态可逐行复核。首次未办外协时仍显示制单，右侧为空。
SELECT m.number AS mps_no, m.status AS mps_status, l.seq, l.quantity AS issued,
       d.number AS process_no, d.status AS process_status, d.process_id, a.quantity AS assigned
FROM mps_order m
JOIN mps_line l ON l.order_id=m.id AND l.deleted=0
LEFT JOIN cooperation_line a ON a.production_line_id=l.production_line_id AND a.mps_line_id=l.id
    AND a.deleted=0 AND a.line_type='OUTPUT'
LEFT JOIN cooperation_document d ON d.id=a.document_id AND d.deleted=0
WHERE m.deleted=0 AND m.number IN ('DEMO-MPS-COST','DEMO-MPS-01')
ORDER BY m.number,l.seq,d.number;

-- 预期为空。按制单行及工序查错绑、漏绑、跨生产订单和超量，原手工行不参与。
SELECT d.mps_id,d.process_id,a.mps_line_id
FROM cooperation_document d
JOIN cooperation_line a ON a.document_id=d.id AND a.deleted=0 AND a.line_type='OUTPUT'
LEFT JOIN mps_order m ON m.id=d.mps_id AND m.deleted=0 AND m.status='APPROVED' AND m.production_id=d.production_id
LEFT JOIN mps_line l ON l.order_id=m.id AND l.deleted=0 AND l.id=a.mps_line_id
    AND l.production_line_id=a.production_line_id AND l.item_id=a.style_id
WHERE d.deleted=0 AND d.kind='process' AND d.status IN ('DRAFT','APPROVED','POSTED')
    AND (d.mps_id IS NOT NULL OR a.mps_line_id IS NOT NULL)
GROUP BY d.mps_id,d.process_id,a.mps_line_id
HAVING COUNT(*)<>COUNT(l.id) OR SUM(a.quantity)>MAX(l.quantity);

-- 预期为空。按制单行合并自制与外协入库，已过账退货抵减。不同工序不重复获得入库额度。
WITH receipts AS (
    SELECT a.mps_line_id,r.id,r.quantity
    FROM cooperation_line a
    JOIN cooperation_line r ON r.source_line_id=a.id AND r.deleted=0
    JOIN cooperation_document d ON d.id=r.document_id AND d.kind='processin' AND d.deleted=0
        AND d.status IN ('DRAFT','APPROVED','POSTED')
    WHERE a.deleted=0 AND a.mps_line_id IS NOT NULL
), movement AS (
    SELECT mps_line_id,quantity FROM receipts
    UNION ALL
    SELECT r.mps_line_id,-t.quantity FROM receipts r
    JOIN cooperation_line t ON t.source_line_id=r.id AND t.deleted=0
    JOIN cooperation_document d ON d.id=t.document_id AND d.deleted=0 AND d.kind='processreturn' AND d.status='POSTED'
    UNION ALL
    SELECT s.mps_line_id,s.quantity FROM stock_line s
    JOIN stock_document d ON d.id=s.document_id AND d.deleted=0 AND d.kind='selfin'
        AND d.status IN ('DRAFT','APPROVED','POSTED')
    WHERE s.deleted=0 AND s.mps_line_id IS NOT NULL
)
SELECT v.mps_line_id, SUM(v.quantity) AS net_received, MAX(l.quantity) AS issued
FROM movement v LEFT JOIN mps_line l ON l.id=v.mps_line_id AND l.deleted=0
GROUP BY v.mps_line_id
HAVING MAX(l.id) IS NULL OR SUM(v.quantity)<0 OR SUM(v.quantity)>MAX(l.quantity);
