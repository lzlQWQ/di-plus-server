-- 只读核对 A1。初始为独立生产订单 10 件，草稿制单 5 件，2 行配码、2 道工序、2 项用料。
SELECT t.order_no,t.total_qty,h.number,h.status,h.total_quantity,
    (SELECT COUNT(*) FROM mps_line l WHERE l.order_id=h.id AND l.deleted=0) AS lines_count,
    (SELECT COUNT(*) FROM mps_step s WHERE s.order_id=h.id AND s.deleted=0) AS steps_count,
    JSON_LENGTH(h.production_data,'$.materials') AS materials_count,
    h.production_version=t.version AS same_version
FROM trade_order t LEFT JOIN mps_order h ON h.production_id=t.id AND h.deleted=0
WHERE t.id=862812430000001 AND t.order_no='DEMO-MO-MPS' AND t.kind='PRODUCTION_ORDER' AND t.deleted=0
ORDER BY h.id;

-- 首批淘宝 3/6、海外 2/4。审核和反审核占用不变，作废或删除释放，分批制单不得超出原行。
WITH occupied AS (
    SELECT l.production_line_id,SUM(l.quantity) AS used_qty
    FROM mps_order h JOIN mps_line l ON l.order_id=h.id AND l.deleted=0
    WHERE h.production_id=862812430000001 AND h.deleted=0 AND h.status IN ('DRAFT','APPROVED')
    GROUP BY l.production_line_id
)
SELECT d.po,d.color,d.size_name,d.quantity AS ordered,COALESCE(o.used_qty,0) AS issued,
    CAST(d.quantity AS DECIMAL(36,8))-CAST(COALESCE(o.used_qty,0) AS DECIMAL(36,8)) AS available,
    IF(COALESCE(o.used_qty,0)<=d.quantity,'符合','超额') AS result
FROM trade_order_line d LEFT JOIN occupied o ON o.production_line_id=d.id
WHERE d.order_id=862812430000001 AND d.deleted=0 ORDER BY d.position_no;

-- 预期空集。核对有效制单来源行、同款约束和单头合计。
SELECT h.number
FROM mps_order h LEFT JOIN mps_line l ON l.order_id=h.id AND l.deleted=0
LEFT JOIN trade_order_line d ON d.id=l.production_line_id AND d.order_id=h.production_id
    AND d.item_id=l.item_id AND d.deleted=0
WHERE h.production_id=862812430000001 AND h.deleted=0 AND h.status IN ('DRAFT','APPROVED')
GROUP BY h.id,h.number,h.total_quantity
HAVING COUNT(l.id)<>COUNT(d.id) OR COUNT(DISTINCT l.item_id)<>1 OR h.total_quantity<>SUM(l.quantity);

-- 预期空集。逐项比对演示制单保存的 BOM 引用、类型与单耗，未关联任何实存批次。
SELECT h.number,b.material_code
FROM mps_order h JOIN trade_order_bom b ON b.order_id=h.production_id AND b.deleted=0
LEFT JOIN JSON_TABLE(h.production_data,'$.materials[*]' COLUMNS(
    bom_key BIGINT PATH '$.bomId',material_key BIGINT PATH '$.materialId',
    is_accessory TINYINT PATH '$.accessoryFlag',qty DECIMAL(20,8) PATH '$.singleQty',
    loss DECIMAL(20,8) PATH '$.lossRate')) j ON j.bom_key=b.id
WHERE h.id=862812430000010 AND h.deleted=0 AND h.status IN ('DRAFT','APPROVED')
    AND (j.bom_key IS NULL OR NOT (j.material_key<=>b.material_id) OR NOT (j.is_accessory<=>b.accessory_flag)
        OR NOT (j.qty<=>b.quantity) OR NOT (j.loss<=>b.loss_rate));
