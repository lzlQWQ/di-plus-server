-- MySQL 8.4，V20261228.09 后，仅授权开发联调人员只读执行。隔离样本按单号、页面样本按 DEMO-EXT- 备注识别。
-- 1. 核对规则、优先级、仓库与用途。使用现有授权人实际新建单据时还须核对推荐结果。
SELECT r.name,r.business,r.priority,r.disabled_flag,w.code AS warehouse,w.type AS warehouse_type,
       w.enabled AS warehouse_enabled,c.code AS material_category
FROM basic_warehouse_rule r
LEFT JOIN basic_warehouse w ON w.id=r.warehouse_id AND w.deleted=0
LEFT JOIN material_category c ON c.id=r.category_id AND c.deleted=0
WHERE r.deleted=0 AND (r.name LIKE 'DEMO-EXT-%' OR r.remark LIKE 'DEMO-EXT-%')
ORDER BY r.priority,r.create_time DESC,r.id DESC LIMIT 50;

-- 2. 以领料行追溯所有有效下游，逐批对比仓内实存、在外、草稿及已审占用。原批实存包含其他单据，不能按领料行重复加总。
WITH picks AS (
    SELECT d.number,d.id AS doc_id,d.warehouse_id,l.id,l.biz_seq,l.material_id,l.stock_id,l.quantity,p.factory_id
    FROM cooperation_document d JOIN cooperation_line l ON l.document_id=d.id AND l.deleted=0
    JOIN cooperation_document p ON p.id=d.source_id AND p.deleted=0
    WHERE d.deleted=0 AND d.status='POSTED' AND d.kind IN ('fabricpick','accessorypick','fabricissue','accessoryissue')
      AND (d.number LIKE 'DEMO-COOP-%' OR d.remark LIKE 'DEMO-EXT-%'
           OR EXISTS (SELECT 1 FROM cooperation_document c WHERE c.source_id=d.id AND c.deleted=0 AND c.remark LIKE 'DEMO-EXT-%'))
), used_qty AS (
    SELECT p.id,
        SUM(IF(d.kind='refund' AND d.status='POSTED',l.quantity,0)) AS refunded,
        SUM(IF(d.kind='consume' AND d.status='POSTED',l.quantity,0)) AS consumed,
        SUM(IF(d.kind='consume' AND d.status='POSTED',COALESCE(l.loss_quantity,0),0)) AS lost,
        SUM(IF(d.status IN ('DRAFT','APPROVED'),l.quantity+COALESCE(l.loss_quantity,0),0)) AS pending
    FROM picks p
    JOIN cooperation_line l ON l.source_line_id=p.id AND l.deleted=0
    JOIN cooperation_document d ON d.id=l.document_id AND d.source_id=p.doc_id AND d.deleted=0 AND d.kind IN ('refund','consume')
    GROUP BY p.id
), balances AS (
    SELECT p.id,p.doc_id,p.number,p.biz_seq,p.material_id,p.warehouse_id,p.factory_id,p.stock_id,p.quantity,
           COALESCE(u.refunded,0) AS refunded,COALESCE(u.consumed,0) AS consumed,COALESCE(u.lost,0) AS lost,
           CAST(p.quantity AS DECIMAL(36,10))-COALESCE(u.refunded+u.consumed+u.lost,0) AS outside_qty,COALESCE(u.pending,0) AS pending
    FROM picks p LEFT JOIN used_qty u ON u.id=p.id
)
SELECT p.number,p.biz_seq,f.code AS factory,m.code AS material,w.code AS warehouse,b.code AS bin_code,r.batch,r.unit,
       p.quantity AS issued,
       (SELECT -SUM(e.delta) FROM supply_event e WHERE e.record_id=p.id AND e.lot_id=p.stock_id
        AND e.action_name IN ('coop-post','coop-reverse')) AS issued_by_events,
       p.refunded,p.consumed,p.lost,p.outside_qty,p.pending,p.outside_qty-p.pending AS available_outside,
       (SELECT SUM(e.delta) FROM supply_event e WHERE e.lot_id=p.stock_id) AS current_lot_stock
FROM balances p
LEFT JOIN partner_archive f ON f.id=p.factory_id AND f.deleted=0
LEFT JOIN basic_warehouse w ON w.id=p.warehouse_id AND w.deleted=0
LEFT JOIN material_item m ON m.id=p.material_id AND m.deleted=0
LEFT JOIN supply_record r ON r.id=p.stock_id AND r.deleted=0
LEFT JOIN basic_location b ON b.id=r.bin_id AND b.warehouse_id=r.warehouse_id AND b.deleted=0
ORDER BY p.number,p.biz_seq LIMIT 300;

-- 3. 逐事件核对退料和核销。退料产生等量反向的在外与仓内流水。核销只减在外，冲销按原实耗和损耗恢复。
SELECT d.number,d.kind,l.biz_seq,p.number AS pick_number,o.create_time,o.version,o.action,
       IF(o.action='post',-1,1)*CAST(o.quantity+o.loss_quantity AS DECIMAL(36,10)) AS outside_delta,
       IF(o.action='post',-1,1)*CAST(o.loss_quantity AS DECIMAL(36,10)) AS included_loss_delta,
       e.delta AS warehouse_delta,e.lot_id AS warehouse_lot
FROM cooperation_outside_event o
JOIN cooperation_document d ON d.id=o.document_id AND d.deleted=0
JOIN cooperation_line l ON l.id=o.line_id AND l.document_id=d.id AND l.deleted=0
JOIN cooperation_document p ON p.id=d.source_id AND p.deleted=0
LEFT JOIN supply_event e ON e.record_id=o.line_id AND e.record_version=o.version
    -- 旧仓储表与外协表的排序规则可能不同，各按自己的动作列匹配固定值。
    AND ((o.action='post' AND e.action_name='coop-post')
      OR (o.action='reverse' AND e.action_name='coop-reverse'))
WHERE d.number LIKE 'DEMO-EXT-%' OR d.remark LIKE 'DEMO-EXT-%' OR p.remark LIKE 'DEMO-EXT-%'
ORDER BY o.create_time,o.id LIMIT 500;

-- 4. 异常清单，正常为空。按单据行分别累计，不联乘两套历史流水。冲销回已审时净额应为零。
WITH sample AS (
    SELECT d.id AS doc_id,d.number,d.kind,d.status,l.id,l.biz_seq,l.source_line_id,l.stock_id,
           IF(d.status='POSTED',l.quantity,0) AS qty,IF(d.status='POSTED',COALESCE(l.loss_quantity,0),0) AS waste,
           p.stock_id AS original_lot
    FROM cooperation_document d JOIN cooperation_line l ON l.document_id=d.id AND l.deleted=0
    JOIN cooperation_document h ON h.id=d.source_id AND h.deleted=0
    LEFT JOIN cooperation_line p ON p.id=l.source_line_id AND p.document_id=h.id AND p.deleted=0
    WHERE d.deleted=0 AND d.kind IN ('refund','consume')
      AND (d.number LIKE 'DEMO-EXT-%' OR d.remark LIKE 'DEMO-EXT-%' OR h.remark LIKE 'DEMO-EXT-%')
), net_events AS (
    SELECT s.id,SUM(IF(o.action='post',1,-1)*CAST(o.quantity AS DECIMAL(36,10))) AS qty,
           SUM(IF(o.action='post',1,-1)*CAST(o.loss_quantity AS DECIMAL(36,10))) AS waste,
           SUM(o.pick_line_id<>s.source_line_id OR o.document_id<>s.doc_id) AS wrong_source
    FROM sample s JOIN cooperation_outside_event o ON o.line_id=s.id GROUP BY s.id
), net_stock AS (
    SELECT s.id,SUM(e.delta) AS qty,SUM(NOT (e.lot_id<=>s.original_lot) OR s.kind='consume') AS wrong_lot
    FROM sample s JOIN supply_event e ON e.record_id=s.id AND e.action_name IN ('coop-post','coop-reverse')
    GROUP BY s.id
)
SELECT s.number,s.biz_seq,s.status,s.qty AS expected_qty,s.waste AS expected_loss,
       n.qty AS outside_qty,n.waste AS outside_loss,t.qty AS stock_qty,n.wrong_source,t.wrong_lot
FROM sample s LEFT JOIN net_events n ON n.id=s.id LEFT JOIN net_stock t ON t.id=s.id
WHERE s.original_lot IS NULL OR NOT (s.original_lot<=>s.stock_id) OR n.wrong_source>0 OR t.wrong_lot>0
   OR s.qty<>COALESCE(n.qty,0) OR s.waste<>COALESCE(n.waste,0) OR IF(s.kind='refund',s.qty,0)<>COALESCE(t.qty,0)
ORDER BY s.number,s.biz_seq LIMIT 100;

-- 5. 自制草稿、已审和已过账共用报工与生产行额度。同生产行的外协入库还要扣除已过账的成品退货。
WITH sample AS (
    SELECT d.number,d.status,l.id,l.biz_seq,l.quantity,l.progress_id,r.production_id,r.number AS progress_number,
           r.quantity-COALESCE(r.rejected,0) AS accepted,h.order_no,p.quantity AS ordered
    FROM stock_document d JOIN stock_line l ON l.document_id=d.id AND l.deleted=0
    JOIN supply_record r ON r.id=l.progress_id AND r.kind='Progress' AND r.deleted=0
    JOIN trade_order_line p ON p.id=r.production_id AND p.deleted=0
    JOIN trade_order h ON h.id=p.order_id AND h.deleted=0
    WHERE d.deleted=0 AND d.kind='selfin' AND (d.number LIKE 'DEMO-EXT-%' OR d.remark LIKE 'DEMO-EXT-%')
), production AS (
    SELECT DISTINCT production_id FROM sample
), own_receipts AS (
    SELECT p.production_id,r.id AS progress_id,SUM(l.quantity) AS used_qty
    FROM production p JOIN supply_record r ON r.production_id=p.production_id AND r.kind='Progress' AND r.deleted=0
    JOIN stock_line l ON l.progress_id=r.id AND l.deleted=0
    JOIN stock_document d ON d.id=l.document_id AND d.kind='selfin' AND d.deleted=0 AND d.status IN ('DRAFT','APPROVED','POSTED')
    GROUP BY p.production_id,r.id
), outsourced AS (
    SELECT p.production_id,SUM(i.quantity-COALESCE((
        SELECT SUM(t.quantity) FROM cooperation_line t
        JOIN cooperation_document h ON h.id=t.document_id AND h.deleted=0 AND h.kind='processreturn' AND h.status='POSTED'
        WHERE t.source_line_id=i.id AND t.deleted=0
    ),0)) AS used_qty
    FROM production p JOIN cooperation_line a ON a.production_line_id=p.production_id AND a.line_type='OUTPUT' AND a.deleted=0
    JOIN cooperation_line i ON i.source_line_id=a.id AND i.deleted=0
    JOIN cooperation_document d ON d.id=i.document_id AND d.kind='processin' AND d.deleted=0 AND d.status IN ('DRAFT','APPROVED','POSTED')
    GROUP BY p.production_id
)
SELECT s.number,s.biz_seq,s.status,s.quantity,s.progress_number,s.accepted,s.accepted-COALESCE(t.used_qty,0) AS progress_remaining,
       s.order_no,s.ordered,COALESCE(u.used_qty,0) AS selfin_used,COALESCE(o.used_qty,0) AS processin_net_used,
       s.ordered-COALESCE(u.used_qty,0)-COALESCE(o.used_qty,0) AS production_remaining
FROM sample s LEFT JOIN own_receipts t ON t.progress_id=s.progress_id
LEFT JOIN (SELECT production_id,SUM(used_qty) AS used_qty FROM own_receipts GROUP BY production_id) u ON u.production_id=s.production_id
LEFT JOIN outsourced o ON o.production_id=s.production_id
ORDER BY s.number,s.biz_seq LIMIT 300;

-- 6. 逐行核对自制和外协入库，物料加工重过账可能有多个历史批次，单据净额含原冲销，批次实存仅看当前批。
WITH receipts AS (
    SELECT d.kind,d.number,d.status,d.warehouse_id,l.bin_id,l.biz_seq,l.id,l.id AS lot_id,l.batch,l.quantity
    FROM stock_document d JOIN stock_line l ON l.document_id=d.id AND l.deleted=0
    WHERE d.deleted=0 AND d.kind='selfin' AND (d.number LIKE 'DEMO-EXT-%' OR d.remark LIKE 'DEMO-EXT-%')
    UNION ALL
    SELECT d.kind,d.number,d.status,d.warehouse_id,l.bin_id,l.biz_seq,l.id,IF(l.style_id IS NULL,r.id,l.id),
           IF(l.style_id IS NULL,r.batch COLLATE utf8mb4_0900_as_cs,CONCAT('PC-',l.id)),l.quantity
    FROM cooperation_document d JOIN cooperation_line l ON l.document_id=d.id AND l.deleted=0
    LEFT JOIN supply_record r ON r.source_id=l.id AND r.deleted=0 AND r.kind='CooperationLot' AND r.status='POSTED'
    WHERE d.deleted=0 AND d.kind IN ('processin','buyin','fabricin','accessoryin')
      AND (d.number LIKE 'DEMO-COOP-%' OR d.remark LIKE 'DEMO-EXT-%')
), totals AS (
    SELECT s.id,COUNT(*) AS event_count,SUM(e.delta) AS net_qty
    FROM receipts s JOIN supply_event e ON e.record_id=s.id
      AND ((s.kind='selfin' AND e.action_name IN ('stock-in','stock-revin'))
        OR (s.kind<>'selfin' AND e.action_name IN ('coop-post','coop-reverse')))
    GROUP BY s.id
)
SELECT s.kind,s.number,s.status,s.biz_seq,w.code AS warehouse,b.code AS bin_code,s.batch,s.quantity,
       COALESCE(t.event_count,0) AS event_count,COALESCE(t.net_qty,0) AS receipt_net,
       (SELECT SUM(e.delta) FROM supply_event e WHERE e.lot_id=s.lot_id) AS current_lot_stock,
       IF((s.bin_id IS NULL OR b.id IS NOT NULL) AND IF(s.status='POSTED',s.quantity,0)=COALESCE(t.net_qty,0),'符合','请复核') AS result
FROM receipts s
LEFT JOIN basic_warehouse w ON w.id=s.warehouse_id AND w.deleted=0
LEFT JOIN basic_location b ON b.id=s.bin_id AND b.deleted=0 AND b.warehouse_id=s.warehouse_id
LEFT JOIN totals t ON t.id=s.id
ORDER BY s.number,s.biz_seq LIMIT 300;
