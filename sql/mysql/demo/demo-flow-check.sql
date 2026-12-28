-- V20261228.41 本机样本只读核验。先运行 demo-flow.sql，再按 demo.md 的交互步骤分阶段复核。
-- 1. 初始数量。复跑不会重新初始化草稿、撤销审核或恢复已移除的行。
WITH counts AS (
    SELECT '销售及规格' AS part,1 AS expected,COUNT(*) AS actual
    FROM sales_order d JOIN sales_order_line l ON l.order_id=d.id AND l.deleted=0
    JOIN product_sku s ON s.id=l.sku_id AND s.deleted=0 AND s.item_id=860723000000303
    WHERE d.id=860728000008001 AND d.number='DEMO-FLOW-SO' AND d.deleted=0
    UNION ALL SELECT '面辅料送货',2,COUNT(*) FROM supply_record
        WHERE (id,kind) IN ((860728000008011,'FabricDelivery'),(860728000008012,'AccessoryDelivery')) AND deleted=0
    UNION ALL SELECT '采购前检及缺陷',2,COUNT(*) FROM supply_record q JOIN supply_inspection_detail t ON t.inspection_id=q.id
        WHERE q.id IN (860728000008013,860728000008014) AND q.source_type='PURCHASE' AND q.source_id=q.purchase_id
          AND q.deleted=0 AND t.deleted=0 AND JSON_LENGTH(t.flaws)>0
    UNION ALL SELECT '送货与前检零变动创建事件',4,COUNT(*) FROM supply_event
        WHERE record_id BETWEEN 860728000008011 AND 860728000008014 AND record_version=0 AND action_name='add' AND delta=0
    UNION ALL SELECT '款色码报价及样品明细',3,COUNT(*) FROM sample_line
        WHERE document_id IN (860728000008041,860728000008042) AND deleted=0
    UNION ALL SELECT '技术分组',4,COUNT(*) FROM product_item_tech_version
        WHERE item_id=860723000000303 AND group_code IN ('grade','fitting','fill','box')
    UNION ALL SELECT '技术明细',6,COUNT(*) FROM product_item_tech_line
        WHERE item_id=860723000000303 AND group_code IN ('grade','fitting','fill','box') AND deleted=0
)
SELECT part,expected,actual,IF(expected=actual,'符合','请复核') AS result FROM counts;

-- 2. 配货转销售不双扣。关闭余量的配货只计已过账销售数量，直接销售另行占用。
WITH commitments AS (
    SELECT l.sales_line_id,SUM(CASE WHEN d.kind='allocate' AND d.status='CLOSED'
        THEN (SELECT COALESCE(SUM(s.quantity),0) FROM stock_line s JOIN stock_document h ON h.id=s.document_id
              WHERE s.source_line_id=l.id AND h.kind='sale' AND h.status='POSTED' AND h.deleted=0 AND s.deleted=0)
        ELSE l.quantity END) AS used_qty
    FROM stock_line l JOIN stock_document d ON d.id=l.document_id
    WHERE l.sales_line_id IN (SELECT id FROM sales_order_line WHERE order_id=860728000008001)
      AND d.kind IN ('allocate','sale') AND d.status IN ('DRAFT','APPROVED','POSTED','CLOSED') AND d.deleted=0 AND l.deleted=0
    GROUP BY l.sales_line_id
)
SELECT d.number,d.status,d.shop,l.po,s.barcode,l.quantity,l.price,l.amount,d.total_quantity,d.total_amount,
    COALESCE(c.used_qty,0) AS occupied,IF(d.status='APPROVED',l.quantity-COALESCE(c.used_qty,0),0) AS available,
    IF(COALESCE(c.used_qty,0)<=l.quantity AND ROUND(l.quantity*l.price,10)=l.amount
       AND SUM(l.quantity) OVER ()=d.total_quantity AND SUM(l.amount) OVER ()=d.total_amount,'符合','请复核') AS result
FROM sales_order d JOIN sales_order_line l ON l.order_id=d.id AND l.deleted=0
LEFT JOIN product_sku s ON s.id=l.sku_id LEFT JOIN commitments c ON c.sales_line_id=l.id
WHERE d.id=860728000008001 AND d.deleted=0 ORDER BY l.seq;

-- 3. 每个明确绑定子款规格的批次单独核实。成品退货回原批，历史空规格不可混入。
WITH lots AS (
    SELECT l.id FROM stock_line l JOIN stock_document d ON d.id=l.document_id
        WHERE l.sku_id=860728000007020 AND l.deleted=0 AND d.deleted=0 AND d.kind IN ('otherin','selfin','transfer')
    UNION SELECT id FROM cooperation_line WHERE sku_id=860728000007020 AND line_type='OUTPUT' AND deleted=0
)
SELECT l.id AS lot_id,SUM(GREATEST(e.delta,0)) AS inbound,SUM(GREATEST(-e.delta,0)) AS outbound,
       SUM(e.delta) AS on_hand,IF(SUM(e.delta)>=0,'符合','请复核') AS result
FROM lots l JOIN supply_event e ON e.lot_id=l.id AND e.delta<>0 GROUP BY l.id ORDER BY l.id;

-- 4. 送货分批转收货。与原采购行、供应商和物料不一致的承接需单独排查。
SELECT d.number,d.status,d.batch,d.roll_number,d.gross_weight,d.net_weight,d.quantity,
       COALESCE(SUM(r.quantity),0) AS received,IF(d.status='APPROVED',d.quantity-COALESCE(SUM(r.quantity),0),0) AS available,
       IF(COALESCE(SUM(r.quantity),0)<=d.quantity AND COUNT(r.id)=SUM(IF(r.purchase_id=d.purchase_id
          AND r.party_id=d.party_id AND r.material_id=d.material_id,1,0)),'符合','请复核') AS result
FROM supply_record d LEFT JOIN supply_record r ON r.source_id=d.id AND r.kind='Receipt' AND r.deleted=0
    AND r.status IN ('DRAFT','APPROVED','POSTED')
WHERE d.id IN (860728000008011,860728000008012) AND d.deleted=0 GROUP BY d.id ORDER BY d.id;

-- 5. 逐卷实测、抽样界限及结果。检验单本身的变动绝对值合计应始终为 0。
SELECT q.number,q.source_type,q.status,q.quantity,q.rejected,JSON_LENGTH(t.rolls) AS rolls,JSON_LENGTH(t.flaws) AS flaws,
       (SELECT SUM(j.qty) FROM JSON_TABLE(t.rolls,'$[*]' COLUMNS(qty DECIMAL(36,10) PATH '$.rollQuantity')) AS j) AS roll_quantity,
       (SELECT SUM(j.qty) FROM JSON_TABLE(t.rolls,'$[*]' COLUMNS(qty DECIMAL(36,10) PATH '$.rollRejected')) AS j) AS roll_rejected,
       q.sampling_level,q.quality_level,q.aql_sample,q.aql_ac,q.aql_re,
       CASE WHEN q.aql_re IS NULL THEN '未采用抽样规则' WHEN q.rejected>=q.aql_re THEN '拒收' ELSE '接收' END AS sampling_result,
       (SELECT COALESCE(SUM(ABS(e.delta)),0) FROM supply_event e WHERE e.record_id=q.id) AS movement
FROM supply_record q LEFT JOIN supply_inspection_detail t ON t.inspection_id=q.id AND t.deleted=0
WHERE q.deleted=0 AND q.kind IN ('FabricQuality','AccessoryQuality')
    AND (q.id IN (860728000008013,860728000008014) OR q.source_id IN (860728000008011,860728000008012)
         OR q.source_id IN (SELECT id FROM supply_record WHERE kind='Receipt' AND source_id IN (860728000008011,860728000008012)))
ORDER BY q.id;

-- 6. 单据净额只取本次业务来源下新办的财务单，按单汇总流水，避免按行重复累计。
WITH origins AS (
    SELECT d.id FROM finance_document d JOIN finance_line l ON l.document_id=d.id AND l.deleted=0
    WHERE d.deleted=0 AND d.kind IN ('receivablestatement','payablestatement') AND (
        (l.source_type='SUPPLY' AND l.source_id=860724000003437)
        OR (l.source_type IN ('SALE','SALE_RETURN') AND l.source_id IN
            (SELECT id FROM stock_line WHERE sku_id=860728000007020)))
), related AS (
    SELECT id FROM origins
    UNION SELECT l.document_id FROM finance_line l WHERE l.deleted=0 AND
        ((l.source_type IN ('payablestatement','receivablestatement') AND l.source_id IN (SELECT id FROM origins))
           OR (l.source_type='payableadjust' AND l.source_id=860728000007041)
           OR (l.source_type='receivableadjust' AND l.source_id=860728000007043))
)
SELECT d.number,d.kind,d.status,d.settled,d.currency_code,d.total_amount,
       (SELECT COUNT(*) FROM finance_entry e WHERE e.document_id=d.id) AS entries,
       (SELECT COALESCE(SUM(e.amount),0) FROM finance_entry e WHERE e.document_id=d.id) AS net,
       (SELECT COALESCE(SUM(m.amount),0) FROM finance_match m WHERE m.target_id=d.id AND m.status IN ('DRAFT','CONFIRMED')) AS matched
FROM finance_document d WHERE d.id IN (SELECT id FROM related) AND d.deleted=0 ORDER BY d.id;

-- 7. 报价按单耗、加工、其他及利润率核验。单件码与借出、归还按明细核验。
SELECT d.number,d.status,d.quote_color,d.quote_size,d.amount,
       ROUND((SUM(l.quantity*l.price)+d.labor_cost+d.other_cost)*(1+d.profit_rate/100),8) AS expected_amount
FROM sample_document d JOIN sample_line l ON l.document_id=d.id AND l.deleted=0
WHERE d.id=860728000008041 AND d.kind='quote' AND d.deleted=0 GROUP BY d.id;
SELECT d.number,d.status,l.color,l.biz_size,l.piece_code,l.quantity,COALESCE(SUM(r.quantity),0) AS returned
FROM sample_document d JOIN sample_line l ON l.document_id=d.id AND l.deleted=0
LEFT JOIN sample_return r ON r.document_id=d.id AND r.line_id=l.id
WHERE d.source_id=860728000008042 AND d.kind='loan' AND d.deleted=0 GROUP BY d.id,l.id ORDER BY d.id,l.biz_seq;

-- 8. 图片只核对是否挂接，不读取图片地址或文件内容。有效返修排期应能按来源评审行追溯。
SELECT d.number,d.status,d.biz_result,l.part,l.review_image_id IS NOT NULL AS has_picture,
       l.point_x,l.point_y,l.annotation IS NOT NULL AS has_annotation,s.number AS schedule,s.status AS schedule_status,
       (SELECT COUNT(*) FROM sample_line a WHERE a.document_id=s.id AND a.repair_line_id=l.id AND a.deleted=0) AS linked_rows
FROM sample_document d JOIN sample_line l ON l.document_id=d.id AND l.deleted=0
LEFT JOIN sample_repair_link k ON k.review_id=d.id LEFT JOIN sample_document s ON s.id=k.schedule_id AND s.deleted=0
WHERE d.source_id=860728000008042 AND d.kind='review' AND d.deleted=0 ORDER BY d.id,l.biz_seq;

-- 9. 分组版本、尺寸单位和审核独立。充绒量按面积乘系数，箱规厘米换算立方米。
SELECT v.group_code,v.version,v.approved_flag,l.name,l.style_size,l.measure_unit,l.measure_value,l.step_before,l.step_after,
       l.fill_area*l.fill_rate AS fill_weight,l.scheme_name,l.pieces,l.box_length*l.box_width*l.box_height/1000000 AS volume
FROM product_item_tech_version v JOIN product_item_tech_line l ON l.item_id=v.item_id AND l.group_code=v.group_code AND l.deleted=0
WHERE v.item_id=860723000000303 AND v.group_code IN ('grade','fitting','fill','box')
ORDER BY v.group_code,l.sort_order;
