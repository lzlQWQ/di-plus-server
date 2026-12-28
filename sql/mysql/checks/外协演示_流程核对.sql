-- 仅供开发库只读核对，浏览器办理的演示单在备注首部标识批次。不要据此重放或更改过账。
-- 第一组核对单据、直接来源、生产订单及金额。物料加工单含不同计量单位，逐物料核对。
SELECT d.kind, d.number, d.status, p.number AS source_number, mo.order_no AS production_number,
       CASE WHEN d.kind <> 'material' THEN d.total_quantity END AS quantity, d.total_amount
FROM cooperation_document d
LEFT JOIN cooperation_document p ON p.id = d.source_id AND p.deleted = 0
LEFT JOIN trade_order mo ON mo.id = d.production_id AND mo.deleted = 0
WHERE d.deleted = 0 AND d.remark LIKE 'DEMO-COOP-1228%'
ORDER BY d.id;

-- 第二组按单和批次核对全部过账及冲销的净变动。仅聚合演示单自身的流水。
SELECT d.kind, d.number, r.batch, r.unit, COUNT(*) AS events, SUM(e.delta) AS net_change
FROM cooperation_document d
JOIN cooperation_line l ON l.document_id = d.id AND l.deleted = 0
JOIN supply_event e ON e.record_id = l.id AND e.action_name IN ('coop-post', 'coop-reverse')
LEFT JOIN supply_record r ON r.id = e.lot_id AND r.lot_id = r.id
WHERE d.deleted = 0 AND d.remark LIKE 'DEMO-COOP-1228%'
GROUP BY d.kind, d.number, e.lot_id, r.batch, r.unit
ORDER BY d.number;

-- 第三组看这次加工入库产生的两个新批次当前实存。包括后续其他领用，未扣草稿预留。
SELECT d.number, r.batch, r.unit, r.quantity AS received, SUM(e.delta) AS on_hand
FROM cooperation_document d
JOIN cooperation_line l ON l.document_id = d.id AND l.deleted = 0
JOIN supply_record r ON r.source_id = l.id AND r.id = r.lot_id AND r.deleted = 0 AND r.status = 'POSTED'
JOIN supply_event e ON e.lot_id = r.id
WHERE d.deleted = 0 AND d.status = 'POSTED' AND d.kind IN ('fabricin', 'accessoryin')
  AND d.remark LIKE 'DEMO-COOP-1228%'
GROUP BY d.number, r.id, r.batch, r.unit, r.quantity
ORDER BY d.number;

-- 第二批补充演示单。初始 3 张草稿和 3 张已审核，其中两张入库只引用同批新单，未过账。
SELECT d.kind, d.number, d.status, d.due_date, p.number AS source_number,
       d.total_quantity, d.total_amount, COUNT(l.id) AS line_count
FROM cooperation_document d
LEFT JOIN cooperation_document p ON p.id = d.source_id AND p.deleted = 0
LEFT JOIN cooperation_line l ON l.document_id = d.id AND l.deleted = 0
WHERE d.deleted = 0 AND d.remark LIKE 'DEMO-COOP-B02%'
GROUP BY d.id, p.number
ORDER BY d.id;
