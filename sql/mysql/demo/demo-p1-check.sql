-- 仅查 di_plus_p1first 的 P1 演示场景。首表为首次导入基线，办理审批、调价、停用等后数值可变化。
-- 执行前切换到隔离库，完整安装 .61~.68，依次执行 demo-p1-production.sql、demo-p1-parameters.sql。
SELECT 'C1 orders' AS scenario,2 AS expected,COUNT(*) AS actual
FROM trade_order t JOIN trade_order_line l ON l.order_id=t.id AND l.deleted=0
WHERE t.kind='PRODUCTION_ORDER' AND t.deleted=0 AND (
    (t.order_no='DEMO-P1-MO' AND t.status='APPROVED' AND l.quantity=20 AND EXISTS (
        SELECT 1 FROM trade_order_milestone m WHERE m.order_id=t.id AND m.node_name='首件确认' AND m.deleted=0))
    OR (t.order_no='DEMO-P1-PENDING' AND t.status='DRAFT' AND l.quantity=5))
UNION ALL
SELECT 'C2 inspection source',1,COUNT(*)
FROM mps_order h JOIN mps_line m ON m.order_id=h.id AND m.deleted=0
JOIN trade_order_line l ON l.id=m.production_line_id AND l.order_id=h.production_id AND l.deleted=0
JOIN trade_order t ON t.id=l.order_id AND t.order_no='DEMO-P1-MO' AND t.deleted=0
WHERE h.number='DEMO-P1-MPS' AND h.deleted=0 AND h.status='APPROVED' AND m.size_name='M' AND m.quantity=10
    AND JSON_LENGTH(h.production_data,'$.measurements')=1 AND JSON_LENGTH(h.production_data,'$.materials')=2
    AND JSON_LENGTH(h.production_data,'$.crafts')=1
    AND JSON_UNQUOTE(JSON_EXTRACT(h.production_data,'$.materials[0].productionLines[0]'))=CAST(l.id AS CHAR)
    AND JSON_UNQUOTE(JSON_EXTRACT(h.production_data,'$.materials[1].productionLines[0]'))=CAST(l.id AS CHAR)
UNION ALL
SELECT 'C3 subcontract',3,COUNT(*)
FROM cooperation_document d JOIN cooperation_line l ON l.document_id=d.id AND l.deleted=0
JOIN mps_order h ON h.id=d.mps_id AND h.production_id=d.production_id AND h.number='DEMO-P1-MPS'
WHERE d.number='DEMO-P1-XP' AND d.status='APPROVED' AND d.deleted=0 AND d.total_amount=52 AND (
    (l.line_type='OUTPUT' AND l.quantity=10 AND l.price=5.2 AND EXISTS (
        SELECT 1 FROM mps_line m WHERE m.order_id=h.id AND m.id=l.mps_line_id AND m.production_line_id=l.production_line_id))
    OR (l.line_type='BOM' AND l.quantity IN (13,60)))
UNION ALL
SELECT 'C3 processing demand',2,COUNT(*)
FROM trade_order t JOIN trade_order_bom b ON b.order_id=t.id AND b.deleted=0
WHERE t.order_no='DEMO-P1-MO' AND t.deleted=0 AND
    (b.material_code,ROUND(t.total_qty*b.quantity*(100+b.loss_rate)/100,8))
        IN (('DEMO-ML-01',26.78),('DEMO-FL-01',121.2))
UNION ALL
SELECT 'C4 price and history',5,
    (SELECT COUNT(*) FROM material_pricing p JOIN trade_order t ON t.order_no='DEMO-P1-FC'
        JOIN material_item m ON m.id=p.material_id AND m.code='DEMO-ML-01'
        WHERE p.id BETWEEN 862812650000011 AND 862812650000014 AND p.status='APPROVED'
            AND p.currency_id IS NULL AND p.unit_name='米' AND p.valid_from='2026-01-01'
            AND ((p.supplier_id IS NULL AND (p.min_qty,p.loss_rate) IN ((0,5),(20,3)))
                OR (p.supplier_id=t.party_id AND (p.min_qty,p.price) IN ((0,22),(20,20)))))
    + (SELECT COUNT(*) FROM trade_order t JOIN trade_order_line l ON l.order_id=t.id AND l.deleted=0
        WHERE t.order_no='DEMO-P1-FC' AND t.status='APPROVED' AND t.deleted=0 AND t.currency_id IS NULL
            AND l.quantity=30 AND l.price=22 AND l.amount=660)
UNION ALL
SELECT 'C4 warning',2,COUNT(*)
FROM stock_document d JOIN stock_line l ON l.document_id=d.id AND l.deleted=0
JOIN basic_warehouse w ON w.id=d.warehouse_id AND w.code='DEMO-WMS-WH-01'
JOIN trade_order t ON t.order_no='DEMO-P1-FC' AND t.warehouse=CONCAT(w.code,' · ',w.name)
JOIN material_item m ON m.id=l.material_id
WHERE d.number='DEMO-P1-SAFE' AND d.kind='safety' AND d.status='APPROVED' AND d.deleted=0
    AND (m.code,l.unit,l.quantity,l.upper_quantity) IN (('DEMO-ML-01','米',500,600),('DEMO-FL-01','粒',5000,6000))
UNION ALL
SELECT 'C5 plans',4,COUNT(*) FROM quality_plan p
WHERE p.id BETWEEN 862812650000021 AND 862812650000024 AND p.published=1 AND p.deleted=0 AND (
    (p.kind='AQL' AND p.effective_date='2028-01-01' AND p.first_qty=51 AND p.last_qty=90
        AND p.sample_qty=13 AND p.accept_limit=1 AND p.reject_limit=2)
    OR (p.effective_date='2026-12-01' AND ((p.kind='FABRIC' AND p.tolerance=0.8 AND p.customer_id IS NULL)
        OR (p.kind='ACCESSORY' AND p.sampling_level='II' AND p.quality_level='2.5' AND p.customer_id IS NULL)
        OR (p.kind='FINISHED' AND EXISTS (SELECT 1 FROM trade_order t WHERE t.order_no='DEMO-P1-MO' AND t.party_id=p.customer_id)))))
UNION ALL
SELECT 'C5 materials',2,COUNT(*) FROM material_item m
WHERE m.deleted=0 AND m.disabled_flag=0 AND (m.code,m.accessory_flag) IN (('DEMO-ML-01',0),('DEMO-FL-01',1));

-- 办理后跟踪。未走对应页面时下列任务、检验、调整和转单结果可为空。
SELECT t.order_no,t.status AS order_status,a.number AS task_no,a.node_name,a.status AS task_status,
    a.remind_count,a.received_at,a.completed_at
FROM trade_order t LEFT JOIN trade_order_task a ON a.production_id=t.id AND a.deleted=0
WHERE t.order_no IN ('DEMO-P1-MO','DEMO-P1-PENDING') ORDER BY t.id,a.id;

SELECT f.number,f.status,f.biz_date,p.name AS plan_name,f.mps_no,f.line_quantity,original.number AS original_no,
    f.inspection_qty,f.good_qty,f.bad_qty,f.passed,
    (SELECT COUNT(*) FROM finished_inspection_line l WHERE l.inspection_id=f.id AND l.deleted=0) AS items
FROM finished_inspection f LEFT JOIN quality_plan p ON p.id=f.plan_id
LEFT JOIN finished_inspection original ON original.id=f.parent_id
WHERE f.mps_no='DEMO-P1-MPS' AND f.deleted=0 ORDER BY f.create_time,f.id;

SELECT d.number,d.total_quantity,d.total_amount,a.status AS adjustment_status,a.document_version
FROM cooperation_document d LEFT JOIN cooperation_adjustment a ON a.document_id=d.id
WHERE d.number='DEMO-P1-XP' ORDER BY a.document_version;

-- 加工单的备注填 DEMO-P1，避免混入其他业务。来源用料计划仅复制，追溯从本加工 BOM 行开始。
SELECT d.number,d.status,b.biz_seq,b.quantity AS bom_qty,t.order_no,t.status AS purchase_status,l.quantity AS purchase_qty,l.price
FROM cooperation_document d JOIN cooperation_line b ON b.document_id=d.id AND b.line_type='BOM' AND b.deleted=0
LEFT JOIN trade_order_line l ON l.processing_line_id=b.id AND l.deleted=0
LEFT JOIN trade_order t ON t.id=l.order_id AND t.deleted=0
WHERE d.kind='material' AND d.remark LIKE 'DEMO-P1%' AND d.deleted=0 ORDER BY d.id,b.biz_seq,t.id;

SELECT t.order_no,t.status,l.item_code,l.quantity,l.price,l.amount,t.deleted
FROM trade_order t JOIN trade_order_line l ON l.order_id=t.id
LEFT JOIN stock_warning_purchase w ON w.id=t.id AND w.line_id=l.id
WHERE t.order_no='DEMO-P1-FC' OR w.safety_line_id IN (862812650000004,862812650000005)
ORDER BY t.create_time,t.id;

SELECT s.kind,s.number,s.status,s.biz_date,p.name AS plan_name,s.aql_sample,s.aql_ac,s.aql_re,
    JSON_LENGTH(d.rolls) AS roll_count,JSON_LENGTH(d.tests) AS test_count
FROM supply_record s JOIN quality_plan p ON p.id=s.quality_plan_id
LEFT JOIN supply_inspection_detail d ON d.inspection_id=s.id AND d.deleted=0
WHERE s.kind IN ('FabricQuality','AccessoryQuality') AND s.deleted=0
    AND p.id IN (862812650000021,862812650000022)
ORDER BY s.biz_date,s.id;
