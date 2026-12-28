-- V20261228.101 只读核对。停写备份后、.100 后、.101 后恢复服务前各运行一次，同时核对 .98。
-- 1. 在 .98 前预留其 29 个主键。升级期间不得并行写菜单。首尾主键应保持一致。
-- automation_page 由 0 变为 1、1。occupied_keys、block_size 应为 0、0、15，其余四项始终为 0。
WITH start_menu AS (
    SELECT COALESCE(MIN(CASE WHEN api_perms='mps:order:suit' THEN id END)-1,
           COALESCE(MAX(id),0)+CASE WHEN COUNT(CASE WHEN menu_no='BUSINESS_AUTOMATION' THEN 1 END)=0 THEN 29 ELSE 0 END) AS last_id
    FROM menu
)
SELECT m.last_id+1 AS first_id,m.last_id+15 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE menu_no='BUSINESS_AUTOMATION' AND menu_type=2 AND deleted=0
           AND visible_flag=1 AND disabled_flag=0 AND path='/business/automation/list'
           AND component='/business/automation/list.vue') AS automation_page,
       (SELECT COUNT(*) FROM menu WHERE CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
              '(^|,)[[:space:]]*(',
              'mps:order:suit|mps:order:autoGenerate|',
              'sales:order:autoAllocate|',
              'order:materialplan:autoHold|order:materialplan:autoTransit|order:materialplan:autoPurchase|',
              'order:fabricrequisition:autoPurchase|',
              'supply:fabricdelivery:autoReceipt|',
              'supply:fabricquality:autoInbound|supply:fabricquality:autoReturn|',
              'order:accessoryrequisition:autoPurchase|',
              'supply:accessorydelivery:autoReceipt|',
              'supply:accessoryquality:autoInbound|supply:accessoryquality:autoReturn|',
              'supply:quality:autoInbound',
              ')[[:space:]]*(,|$)')) AS occupied_keys,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN m.last_id+1 AND m.last_id+15) AS block_size,
       (SELECT COUNT(*) FROM menu WHERE parent_id BETWEEN m.last_id+1 AND m.last_id+15
           OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+15) AS stray_links,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+15) AS role_grants,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+15) AS direct_grants,
       (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP '/(openapi|admin)/sales/order/(adjust|[^/]+/production)(/|$)') AS endpoint_conflicts
FROM start_menu m;

-- 2. 应有 15 行，prerequisites 始终为 1。各项 occupied_slots、valid_count 依次为 0、0、1。
-- 比对备份，原有菜单及授权须保持不变。任一差异均停止升级，核清后再继续。
WITH expected AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(permission_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS permission_code,
           CONVERT(title USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS title,seq,offset_id
    FROM (VALUES
        ROW('MPS_ORDER','mps:order:suit','按子款下达',22,0),
        ROW('MPS_ORDER','mps:order:autoGenerate','审核联动下达',23,1),
        ROW('SALES_ORDER','sales:order:autoAllocate','审核自动配货',33,2),
        ROW('MATERIAL_PLAN','order:materialplan:autoHold','自动抵扣库存',32,3),
        ROW('MATERIAL_PLAN','order:materialplan:autoTransit','自动抵扣在途',33,4),
        ROW('MATERIAL_PLAN','order:materialplan:autoPurchase','审核自动转采购',34,5),
        ROW('FABRIC_REQUISITION','order:fabricrequisition:autoPurchase','审核自动转采购',30,6),
        ROW('SUPPLY_FABRIC_DELIVERY','supply:fabricdelivery:autoReceipt','审核自动生成收货单',30,7),
        ROW('SUPPLY_FABRIC_QUALITY','supply:fabricquality:autoInbound','质检合格自动入库',32,8),
        ROW('SUPPLY_FABRIC_QUALITY','supply:fabricquality:autoReturn','审核自动生成退货单',33,9),
        ROW('ACCESSORY_REQUISITION','order:accessoryrequisition:autoPurchase','审核自动转采购',30,10),
        ROW('SUPPLY_ACCESSORY_DELIVERY','supply:accessorydelivery:autoReceipt','审核自动生成收货单',30,11),
        ROW('SUPPLY_ACCESSORY_QUALITY','supply:accessoryquality:autoInbound','质检合格自动入库',32,12),
        ROW('SUPPLY_ACCESSORY_QUALITY','supply:accessoryquality:autoReturn','审核自动生成退货单',33,13),
        ROW('SUPPLY_QUALITY','supply:quality:autoInbound','质检合格自动入库',30,14)
    ) AS items(page_no,permission_code,title,seq,offset_id)
), pages AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route,
           CONVERT(query_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS query_code
    FROM (VALUES
        ROW('MPS_ORDER','/business/mps/order/list','mps:order:query'),
        ROW('SALES_ORDER','/business/sales/order/list','sales:order:query'),
        ROW('MATERIAL_PLAN','/business/order/material-plan/list','order:materialplan:query'),
        ROW('FABRIC_REQUISITION','/business/order/fabric-requisition/list','order:fabricrequisition:query'),
        ROW('SUPPLY_FABRIC_DELIVERY','/business/supply/fabric-delivery/list','supply:fabricdelivery:query'),
        ROW('SUPPLY_FABRIC_QUALITY','/business/supply/fabric-quality/list','supply:fabricquality:query'),
        ROW('ACCESSORY_REQUISITION','/business/order/accessory-requisition/list','order:accessoryrequisition:query'),
        ROW('SUPPLY_ACCESSORY_DELIVERY','/business/supply/accessory-delivery/list','supply:accessorydelivery:query'),
        ROW('SUPPLY_ACCESSORY_QUALITY','/business/supply/accessory-quality/list','supply:accessoryquality:query'),
        ROW('SUPPLY_QUALITY','/business/supply/quality/list','supply:quality:query')
    ) AS items(page_no,route,query_code)
)
SELECT e.permission_code,COUNT(DISTINCT p.id,b.id) AS prerequisites,COUNT(a.id) AS occupied_slots,
       COUNT(CASE WHEN a.id=h.id+e.offset_id AND a.context_menu_id=p.id AND a.menu_type=3 AND a.perms_type=1
           AND a.visible_flag=1 AND a.disabled_flag=0 AND a.menu_name=e.title AND a.sort=e.seq
           AND a.api_perms=e.permission_code AND a.web_perms=e.permission_code THEN 1 END) AS valid_count
FROM expected e JOIN pages v ON v.page_no=e.page_no
LEFT JOIN menu h ON h.api_perms='mps:order:suit' AND h.deleted=0
LEFT JOIN menu p ON p.menu_no=e.page_no AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
    AND p.path=v.route AND p.component=CONCAT(v.route,'.vue')
LEFT JOIN menu b ON b.parent_id=p.id AND b.context_menu_id=p.id AND b.menu_type=3 AND b.deleted=0
    AND b.disabled_flag=0 AND b.perms_type=1 AND b.api_perms=v.query_code AND b.web_perms=b.api_perms
LEFT JOIN menu a ON a.parent_id=p.id AND a.deleted=0 AND (a.sort=e.seq OR a.menu_name=e.title)
GROUP BY e.permission_code ORDER BY MIN(e.offset_id);
