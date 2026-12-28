-- 只读。di_plus_p1ext 首次执行 demo-p1-ext.sql 后先看第一张表。办理后以其余查询为准。
SELECT 'company defaults' AS scenario,1 AS expected,COUNT(*) AS actual
FROM business_automation WHERE id=1 AND version=1 AND JSON_LENGTH(settings)=0
UNION ALL
SELECT 'customer switches',2,COUNT(*) FROM customer_archive
WHERE deleted=0 AND status=1 AND (code,is_sub_gen_mps) IN (('DEMO-EXT-CU',1),('DEMO-CU-02',0))
UNION ALL
SELECT 'set parts',2,COUNT(*) FROM product_set_part p JOIN product_item i ON i.id=p.child_item_id
WHERE p.set_item_id=862812870000003 AND p.deleted=0 AND i.disabled_flag=0 AND i.deleted=0
    AND (i.code,p.quantity,p.primary_flag,p.sort_order) IN (('DEMO-EXT-01',1,1,1),('DEMO-EXT-02',2,0,2))
UNION ALL
SELECT 'approved sku',9,COUNT(*) FROM product_sku s
JOIN product_item_color c ON c.id=s.item_color_id AND c.item_id=s.item_id AND c.disabled_flag=0 AND c.deleted=0
JOIN product_item_size z ON z.id=s.item_size_id AND z.item_id=s.item_id AND z.disabled_flag=0 AND z.deleted=0
WHERE s.item_id BETWEEN 862812870000001 AND 862812870000003 AND s.deleted=0
    AND s.price_approved_flag=1 AND s.barcode_approved_flag=1 AND s.barcode_approver_id IS NOT NULL
    AND s.disabled_flag=IF(s.item_id=862812870000003 AND z.code='L',1,0)
UNION ALL
SELECT 'size mappings',6,COUNT(*) FROM product_set_sku x
JOIN product_set_part p ON p.id=x.part_id AND p.set_item_id=862812870000003 AND p.deleted=0
JOIN product_sku s ON s.id=x.set_sku_id AND s.item_id=p.set_item_id AND s.deleted=0
JOIN product_sku c ON c.id=x.child_sku_id AND c.item_id=p.child_item_id AND c.deleted=0 AND c.disabled_flag=0
JOIN product_item_size a ON a.id=s.item_size_id JOIN product_item_size b ON b.id=c.item_size_id AND b.code=a.code
JOIN product_item_color v ON v.id=c.item_color_id
WHERE x.deleted=0 AND v.code=IF(p.primary_flag=1,'DEMO-NV','DEMO-GN')
UNION ALL
SELECT 'draft orders',5,COUNT(*) FROM trade_order t JOIN customer_archive c ON c.id=t.party_id
WHERE t.id BETWEEN 862812870000101 AND 862812870000105 AND t.status='DRAFT' AND t.deleted=0
    AND t.kind='PRODUCTION_ORDER' AND t.total_qty=5 AND t.total_amount=1790
    AND c.is_sub_gen_mps=IF(t.order_no='DEMO-EXT-OFF',0,1)
UNION ALL
SELECT 'production lines',10,COUNT(*) FROM trade_order_line l JOIN trade_order t ON t.id=l.order_id
WHERE t.id BETWEEN 862812870000101 AND 862812870000105 AND l.item_id=862812870000003
    AND l.deleted=0 AND l.color_code='DEMO-NV' AND l.price=358
    AND ((l.position_no=1 AND l.size_name='S' AND l.quantity=3)
        OR (l.position_no=2 AND l.size_name=IF(t.order_no='DEMO-EXT-FAIL','L','M') AND l.quantity=2))
UNION ALL
SELECT 'no prebuilt mps',0,COUNT(*) FROM mps_order WHERE production_id BETWEEN 862812870000101 AND 862812870000105;

-- 三项只读配置和版本。默认项可能未落库，以管理端 GET /admin/automation 解析值为准。
SELECT version,JSON_EXTRACT(settings,'$.orderGenMpsEnabled') AS auto_create,
    JSON_EXTRACT(settings,'$.orderGenMps') AS suffix_mode,JSON_EXTRACT(settings,'$.orderGenMpsApprove') AS auto_approve
FROM business_automation WHERE id=1;

-- 先看生产单状态和累计制单数，失败回滚时应保留 DRAFT 且没有任何制单，包括作废和删除记录。
SELECT t.order_no,t.status AS production_status,t.version,COUNT(h.id) AS all_headers,
    COUNT(CASE WHEN h.deleted=0 AND h.status<>'VOID' THEN 1 END) AS active_headers
FROM trade_order t LEFT JOIN mps_order h ON h.production_id=t.id
WHERE t.id BETWEEN 862812870000101 AND 862812870000105
GROUP BY t.id,t.order_no,t.status,t.version ORDER BY t.id;

-- 核对后缀、制单状态、件数和套数。子件 3/2 与 6/4 均折算成 S 3 套、M 2 套；整套不再重复下达。
SELECT t.order_no,h.number,h.status,h.total_quantity,m.item_code,m.color,m.size_name,m.quantity,
    m.pieces_per_set,m.quantity/COALESCE(m.pieces_per_set,1) AS sets_used,l.quantity AS ordered_sets,
    s.barcode AS set_barcode,c.barcode AS child_barcode
FROM trade_order t JOIN mps_order h ON h.production_id=t.id AND h.deleted=0 AND h.status<>'VOID'
JOIN mps_line m ON m.order_id=h.id AND m.deleted=0
JOIN trade_order_line l ON l.id=m.production_line_id AND l.order_id=t.id
LEFT JOIN product_sku s ON s.id=m.set_sku_id LEFT JOIN product_sku c ON c.id=m.child_sku_id
WHERE t.id BETWEEN 862812870000101 AND 862812870000105 ORDER BY t.id,h.id,l.position_no;

-- 异常行应为空。按生产配码与组成分别核销，普通整套与任意子件不可并存。
SELECT t.order_no,l.position_no,h.split_part_id,l.quantity AS ordered_sets,
    SUM(m.quantity/COALESCE(m.pieces_per_set,1)) AS sets_used
FROM trade_order t JOIN mps_order h ON h.production_id=t.id AND h.deleted=0 AND h.status<>'VOID'
JOIN mps_line m ON m.order_id=h.id AND m.deleted=0 JOIN trade_order_line l ON l.id=m.production_line_id
LEFT JOIN product_set_part p ON p.id=h.split_part_id AND p.child_item_id=m.item_id AND p.set_item_id=l.item_id
LEFT JOIN product_set_sku x ON x.part_id=p.id AND x.set_sku_id=m.set_sku_id AND x.child_sku_id=m.child_sku_id AND x.deleted=0
LEFT JOIN (
    SELECT other_h.production_id,other_m.production_line_id
    FROM mps_order other_h JOIN mps_line other_m ON other_m.order_id=other_h.id
    WHERE other_h.production_id BETWEEN 862812870000101 AND 862812870000105
        AND other_h.deleted=0 AND other_h.status<>'VOID' AND other_m.deleted=0
    GROUP BY other_h.production_id,other_m.production_line_id
    HAVING MIN(other_h.split_part_id IS NULL)<>MAX(other_h.split_part_id IS NULL)
) mixed ON mixed.production_id=t.id AND mixed.production_line_id=l.id
WHERE t.id BETWEEN 862812870000101 AND 862812870000105
GROUP BY t.id,t.order_no,l.id,l.position_no,l.quantity,h.split_part_id
HAVING sets_used>l.quantity
    OR MAX(l.order_id<>t.id)=1
    OR MAX(IF(h.split_part_id IS NULL,m.set_item_id IS NOT NULL OR m.item_id<>l.item_id,
        x.id IS NULL OR p.quantity<>m.pieces_per_set OR h.split_item_id<>m.item_id OR m.set_item_id<>l.item_id))=1
    OR COUNT(mixed.production_id)>0;
