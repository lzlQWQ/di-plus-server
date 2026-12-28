-- 只读。MySQL 8.4，适用于 V20261228.16 及 demo-business.sql，第 4 项需完成 V20261228.47。仅核对指定样本，按 demo.md 区分各阶段。
-- 1. 明细合计、汇率和过账/冲销方向。余额仅合计六张样本，不能代表该往来单位的全部余额。
WITH docs AS (
    SELECT d.id,d.number,d.status,d.kind,d.partner_type,d.partner_id,d.currency_code,d.exchange_rate,d.total_amount,d.base_amount,
           IF(d.status='POSTED',IF(d.kind='advance',-1,1),0) AS direction,
           (SELECT SUM(l.amount) FROM finance_line l WHERE l.document_id=d.id AND l.deleted=0) AS line_sum
    FROM finance_document d WHERE d.deleted=0 AND d.number LIKE 'DEMO-BIZ-%'
), entries AS (
    SELECT e.document_id,COUNT(*) AS event_count,SUM(e.amount) AS net,SUM(e.base_amount) AS base_net
    FROM finance_entry e JOIN docs d ON d.id=e.document_id GROUP BY e.document_id
)
SELECT d.number,d.status,d.total_amount,d.line_sum,COALESCE(e.net,0) AS net,
       SUM(COALESCE(e.net,0)) OVER (PARTITION BY d.partner_type,d.partner_id,d.currency_code) AS sample_balance,
       IF(d.line_sum=d.total_amount AND ROUND(d.line_sum*d.exchange_rate,2)=d.base_amount
          AND COALESCE(e.event_count,0)=CASE d.status WHEN 'POSTED' THEN 1 WHEN 'REVERSED' THEN 2 ELSE 0 END
          AND COALESCE(e.net,0)=d.direction*d.total_amount AND COALESCE(e.base_net,0)=d.direction*d.base_amount,
          '符合','请复核') AS result
FROM docs d LEFT JOIN entries e ON e.document_id=d.id ORDER BY d.id;

-- 2. 继承同一收货、采购行、物料及仓库。旧来料质检和两种新检验共同占用送检额度。
WITH claims AS (
    SELECT source_id,SUM(quantity) AS occupied FROM supply_record
    WHERE deleted=0 AND kind IN ('Quality','FabricQuality','AccessoryQuality') AND status IN ('DRAFT','APPROVED')
      AND source_id IN (860728000006021,860728000006022) GROUP BY source_id
)
SELECT r.number AS receipt,r.status AS receipt_status,r.quantity AS received,r.unit,q.number AS inspection,
       q.status AS inspection_status,q.inspection_type,q.sample_quantity,q.rejected,q.quantity-q.rejected AS qualified,
       r.quantity-COALESCE(c.occupied,0) AS uninspected,
       CASE WHEN q.id IS NULL THEN '待补检验单'
            WHEN r.status='APPROVED' AND q.purchase_id=r.purchase_id AND q.material_id=r.material_id
              AND q.purchase_order_id=r.purchase_order_id AND q.warehouse_id=r.warehouse_id AND q.batch=r.batch
              AND q.kind=IF(m.accessory_flag,'AccessoryQuality','FabricQuality')
              AND COALESCE(c.occupied,0)<=r.quantity AND q.inspector_id IS NOT NULL AND q.quantity>0
              AND ((q.inspection_type='FULL' AND q.sample_quantity IS NULL)
                   OR (q.inspection_type='SAMPLE' AND q.sample_quantity>0 AND q.sample_quantity<=q.quantity))
              AND q.rejected BETWEEN 0 AND COALESCE(q.sample_quantity,q.quantity)
              AND (q.rejected=0 OR LENGTH(TRIM(q.defect))>0) THEN '符合' ELSE '请复核' END AS result
FROM supply_record r JOIN material_item m ON m.id=r.material_id AND m.deleted=0
LEFT JOIN supply_record q ON q.source_id=r.id AND q.deleted=0 AND q.number IN ('DEMO-BIZ-QF','DEMO-BIZ-QA')
LEFT JOIN claims c ON c.source_id=r.id
WHERE r.number IN ('DEMO-BIZ-RF','DEMO-BIZ-RA') AND r.kind='Receipt' AND r.deleted=0 ORDER BY r.id;

-- 3. 按配货来源追溯系统生成的销售单。配货不记实存，销售出库、次品退厂记负数，客户退货记正数。
WITH movements AS (
    SELECT d.id,d.number,d.status,d.kind,l.id AS line_id,l.lot_id,l.quantity,l.price,l.amount,l.source_line_id,
           p.number AS source_number,p.status AS source_status,p.kind AS source_kind,s.price AS source_price,
           s.quantity AS source_quantity,s.lot_id AS source_lot,p.customer_id=d.customer_id AS same_customer,
           (SELECT COALESCE(SUM(delta),0) FROM supply_event WHERE record_id=l.id AND lot_id=l.lot_id) AS net
    FROM stock_document d JOIN stock_line l ON l.document_id=d.id AND l.deleted=0
    LEFT JOIN stock_line s ON s.id=l.source_line_id AND s.deleted=0
    LEFT JOIN stock_document p ON p.id=s.document_id AND p.deleted=0
    WHERE d.deleted=0 AND (d.number LIKE 'DEMO-BIZ-%' OR (d.kind='sale' AND p.number='DEMO-BIZ-ALLOC'))
)
SELECT number,status,source_number,CONCAT('PC-',lot_id) AS batch,quantity,price,amount,net,
       IF(net=CASE WHEN status<>'POSTED' OR kind='allocate' THEN 0 WHEN kind='salereturn' THEN quantity ELSE -quantity END
          AND (kind NOT IN ('sale','salereturn') OR (source_status='POSTED' AND source_lot=lot_id AND same_customer
              AND source_kind=IF(kind='sale','allocate','sale') AND quantity<=source_quantity
              AND amount=ROUND(price*quantity,10) AND (kind='sale' OR price=source_price))), '符合','请复核') AS result
FROM movements ORDER BY id,line_id;

-- 4. 原外协入库批次每个有非零流水的自然月。包含全部下游和跨月冲销，按实际发生月份滚算。
WITH monthly AS (
    SELECT d.warehouse_id,l.id AS lot_id,CAST(DATE_FORMAT(e.event_time,'%Y-%m-01') AS DATE) AS period_start,
           SUM(GREATEST(e.delta,0)) AS received,SUM(GREATEST(-e.delta,0)) AS shipped,SUM(e.delta) AS change_qty
    FROM cooperation_document d JOIN cooperation_line l ON l.document_id=d.id AND l.line_type='OUTPUT'
    JOIN supply_event e ON e.lot_id=l.id AND e.delta<>0
    WHERE d.number='DEMO-COOP-PROCESSIN' AND d.kind='processin' AND l.style_id IS NOT NULL
    GROUP BY d.warehouse_id,l.id,period_start
), ledger AS (
    SELECT m.*,SUM(change_qty) OVER (PARTITION BY lot_id ORDER BY period_start) AS closing FROM monthly m
)
SELECT CONCAT('PC-',l.lot_id) AS batch,l.period_start,l.closing-l.change_qty AS opening,l.received,l.shipped,l.closing,
       IF(s.closed=1,'已月结','试算') AS month_status
FROM ledger l LEFT JOIN stock_month s ON s.warehouse_id=l.warehouse_id AND s.stock_type='finished' AND s.period_start=l.period_start
ORDER BY l.period_start,l.lot_id;

-- 5. 仅统计演示公开款。有效期两端留空时不限制起止日。
SELECT i.code,COUNT(*) AS barcodes,SUM(s.price_approved_flag) AS approved_prices,
       SUM(s.tag_price IS NOT NULL OR s.out_price IS NOT NULL OR s.cost_price IS NOT NULL) AS priced,
       SUM(s.effective_from IS NULL AND s.effective_to IS NULL) AS unlimited_dates
FROM product_sku s JOIN product_item i ON i.id=s.item_id AND i.owner_set_id IS NULL AND i.deleted=0
WHERE s.deleted=0 AND s.barcode LIKE 'DEMO-SKU-%' AND i.code LIKE 'DEMO-KH-%'
GROUP BY i.code ORDER BY i.code;

-- 6. 原外协成品批次当前实存、预占和可用。配货只扣已过账的销售，销售草稿承接配货时不重复扣。
WITH lots AS (
    SELECT l.id FROM cooperation_line l JOIN cooperation_document h ON h.id=l.document_id
    WHERE h.number='DEMO-COOP-PROCESSIN' AND h.status='POSTED' AND h.deleted=0 AND l.deleted=0
        AND l.line_type='OUTPUT' AND l.style_id IS NOT NULL
), pending AS (
    SELECT l.lot_id,CASE
        WHEN d.kind='allocate' THEN l.quantity-COALESCE((
            SELECT SUM(s.quantity) FROM stock_line s JOIN stock_document h ON h.id=s.document_id
            WHERE s.source_line_id=l.id AND h.kind='sale' AND h.status='POSTED' AND h.deleted=0 AND s.deleted=0),0)
        WHEN d.kind='sale' AND l.source_line_id IS NOT NULL THEN 0
        WHEN d.kind IN ('transfer','sale','otherout','roll','factoryreject') THEN l.quantity
        WHEN d.kind='adjust' AND l.quantity<0 THEN -l.quantity
        WHEN d.kind='count' AND l.difference<0 THEN -l.difference
        ELSE 0 END AS qty
    FROM lots t JOIN stock_line l ON l.lot_id=t.id JOIN stock_document d ON d.id=l.document_id
    WHERE l.deleted=0 AND d.deleted=0 AND (d.status IN ('DRAFT','APPROVED') OR (d.kind='allocate' AND d.status='POSTED'))
    UNION ALL
    SELECT l.source_line_id,l.quantity FROM lots t JOIN cooperation_line l ON l.source_line_id=t.id
    JOIN cooperation_document d ON d.id=l.document_id
    WHERE l.deleted=0 AND d.deleted=0 AND d.kind='processreturn' AND d.status IN ('DRAFT','APPROVED')
), balances AS (
    SELECT t.id,(SELECT SUM(e.delta) FROM supply_event e WHERE e.lot_id=t.id) AS on_hand,
           COALESCE((SELECT SUM(p.qty) FROM pending p WHERE p.lot_id=t.id),0) AS reserved_qty
    FROM lots t
)
SELECT CONCAT('PC-',id) AS batch,on_hand,reserved_qty,on_hand-reserved_qty AS available
FROM balances ORDER BY id;
