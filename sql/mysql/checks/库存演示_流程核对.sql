-- 限获授权的开发联调人员只读核对。隔离样本按单号识别，页面新建的演示单按备注前缀识别。
-- 1. 明细与来源，显示实盘、差异、安全上限。已作废和已冲销的原单保留。
SELECT d.number,d.kind,d.status,d.biz_date,w.code AS warehouse,tw.code AS destination,l.biz_seq,
       COALESCE(m.code,p.code) AS item_code,l.po,l.color,l.biz_size,l.spec,l.unit,l.quantity,
       l.book_quantity,l.difference,l.upper_quantity,l.price,l.amount,l.lot_id AS source_lot,
       l.batch,l.barcode
FROM stock_document d
JOIN stock_line l ON l.document_id=d.id AND l.deleted=0
LEFT JOIN basic_warehouse w ON w.id=d.warehouse_id
LEFT JOIN basic_warehouse tw ON tw.id=d.target_warehouse_id
LEFT JOIN material_item m ON m.id=l.material_id
LEFT JOIN product_item p ON p.id=l.style_id
WHERE d.deleted=0 AND (d.number LIKE 'DEMO-STOCK-%' OR d.remark LIKE 'DEMO-STOCK-%')
ORDER BY d.id,l.biz_seq LIMIT 300;

-- 2. 每次过账及冲销。调拨和拆卷每行必须同时记一出一入。按实际记账时间查看收发存。
SELECT d.number,l.biz_seq,e.record_version,e.event_time,e.action_name,e.lot_id,l.unit,e.delta,
       SUM(e.delta) OVER (PARTITION BY d.id,l.id,e.record_version) AS line_version_net
FROM stock_document d
JOIN stock_line l ON l.document_id=d.id
JOIN supply_event e ON e.record_id=l.id AND e.action_name IN ('stock-in','stock-out','stock-revin','stock-revout')
WHERE d.number LIKE 'DEMO-STOCK-%' OR d.remark LIKE 'DEMO-STOCK-%'
ORDER BY e.event_time,e.id LIMIT 500;

-- 3. 以单据当前状态推算每行在来源和目标批次上的累计净变动，与冲销后实际净额比较。
-- 正常应为空。此处同时检查草稿、已审和已作废是否有残余变动，调拨及卷匹分开核对出入两端。
WITH sample_lines AS (
    SELECT d.number,d.kind,d.status,l.id,l.biz_seq,l.lot_id,l.quantity,l.difference
    FROM stock_document d JOIN stock_line l ON l.document_id=d.id AND l.deleted=0
    WHERE d.deleted=0 AND (d.number LIKE 'DEMO-STOCK-%' OR d.remark LIKE 'DEMO-STOCK-%')
), moves AS (
    SELECT l.id,l.id AS lot_id,l.quantity AS expected,0 AS actual FROM sample_lines l
    WHERE l.status='POSTED' AND l.kind IN ('otherin','transfer','roll')
    UNION ALL
    SELECT l.id,l.lot_id,CASE l.kind WHEN 'count' THEN l.difference WHEN 'adjust' THEN l.quantity ELSE -l.quantity END,0
    FROM sample_lines l WHERE l.status='POSTED' AND l.kind IN ('transfer','roll','sale','otherout','count','adjust')
    UNION ALL
    SELECT l.id,e.lot_id,0,e.delta FROM sample_lines l JOIN supply_event e ON e.record_id=l.id
    WHERE e.action_name IN ('stock-in','stock-out','stock-revin','stock-revout')
)
SELECT l.number,l.biz_seq,l.status,x.lot_id,SUM(x.expected) AS expected_net,SUM(x.actual) AS actual_net
FROM moves x JOIN sample_lines l ON l.id=x.id
GROUP BY l.number,l.biz_seq,l.status,x.lot_id
HAVING NOT (SUM(x.expected)<=>SUM(x.actual))
ORDER BY l.number,l.biz_seq LIMIT 100;

-- 4. 本批新建的有效库存批次。实存含所有上下游流水，预占列仅含库存单据，不含其他模块的预留和领用。
-- 逐批先汇总再关联，避免两卷共用来源或多个出库草稿把流水倍增。其他来源批次不计入此批。
WITH lots AS (
    SELECT l.id,IF(d.kind='transfer',d.target_warehouse_id,d.warehouse_id) AS warehouse_id,
           l.material_id,l.style_id,l.batch,l.unit
    FROM stock_document d JOIN stock_line l ON l.document_id=d.id AND l.deleted=0
    WHERE d.deleted=0 AND d.status='POSTED' AND d.kind IN ('otherin','transfer','roll')
      AND (d.number LIKE 'DEMO-STOCK-%' OR d.remark LIKE 'DEMO-STOCK-%')
), balances AS (
    SELECT e.lot_id,SUM(GREATEST(e.delta,0)) AS inbound,SUM(GREATEST(-e.delta,0)) AS outbound,SUM(e.delta) AS balance
    FROM lots s JOIN supply_event e ON e.lot_id=s.id GROUP BY e.lot_id
), pending AS (
    SELECT l.lot_id,SUM(CASE
        WHEN d.kind IN ('transfer','roll','otherout','sale') THEN l.quantity
        WHEN d.kind='count' AND l.difference<0 THEN -l.difference
        WHEN d.kind='adjust' AND l.quantity<0 THEN -l.quantity ELSE 0 END) AS reserved_qty
    FROM lots s JOIN stock_line l ON l.lot_id=s.id AND l.deleted=0
    JOIN stock_document d ON d.id=l.document_id AND d.deleted=0 AND d.status IN ('DRAFT','APPROVED')
    GROUP BY l.lot_id
)
SELECT w.code AS warehouse,COALESCE(m.code,p.code) AS item_code,s.batch,s.id AS lot_id,s.unit,
       b.inbound,b.outbound,b.balance,COALESCE(t.reserved_qty,0) AS stock_pending,
       SUM(b.balance) OVER (PARTITION BY s.warehouse_id,s.material_id,s.style_id,s.unit) AS sample_warehouse_balance
FROM lots s
LEFT JOIN balances b ON b.lot_id=s.id
LEFT JOIN pending t ON t.lot_id=s.id
LEFT JOIN basic_warehouse w ON w.id=s.warehouse_id
LEFT JOIN material_item m ON m.id=s.material_id
LEFT JOIN product_item p ON p.id=s.style_id
ORDER BY w.code,item_code,s.batch LIMIT 300;
