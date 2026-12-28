-- V20261228.69 至 .70 只读核对。停写备份后、升级完成恢复服务前各执行一次，任一差异均需停止复核。
-- 1. 四个上级目录、五个原页面及查询权限。前后均为 1，另与备份逐行比对菜单、布局及原授权。
SELECT (SELECT COUNT(*) FROM menu WHERE menu_no='ORDER_PRODUCTION_ROOT' AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0) AS order_production_root,
       (SELECT COUNT(*) FROM menu WHERE menu_no='QUALITY_INSPECTION_ROOT' AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0) AS quality_inspection_root,
       (SELECT COUNT(*) FROM menu WHERE menu_no='MATERIAL_ROOT' AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0) AS material_root,
       (SELECT COUNT(*) FROM menu WHERE menu_no='QUALITY_ROOT' AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0) AS quality_root,
       (SELECT COUNT(*) FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_PROCESS' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/process/list' AND p.component='/business/cooperation/process/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='cooperation:process:query' AND a.web_perms=a.api_perms) AS cooperation_process,
       (SELECT COUNT(*) FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='COOPERATION_MATERIAL' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cooperation/material/list' AND p.component='/business/cooperation/material/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='cooperation:material:query' AND a.web_perms=a.api_perms) AS cooperation_material,
       (SELECT COUNT(*) FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='STOCK_WARNING' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/warning/list' AND p.component='/business/stock/warning/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='stock:warning:query' AND a.web_perms=a.api_perms) AS stock_warning,
       (SELECT COUNT(*) FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_FABRIC_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/fabric-quality/list' AND p.component='/business/supply/fabric-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:fabricquality:query' AND a.web_perms=a.api_perms) AS supply_fabric_quality,
       (SELECT COUNT(*) FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_ACCESSORY_QUALITY' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/accessory-quality/list' AND p.component='/business/supply/accessory-quality/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:accessoryquality:query' AND a.web_perms=a.api_perms) AS supply_accessory_quality;

-- 2. occupied_keys 和 block_size 由 0 变为 85。stray_links 及其后各项始终为 0。
WITH start_menu AS (
    SELECT COALESCE(MIN(CASE WHEN menu_no='ORDER_TASK' THEN id END)-1,MAX(id),0) AS last_id FROM menu
)
SELECT m.last_id+1 AS first_id,m.last_id+85 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE menu_no IN ('ORDER_TASK','FINISHED_INSPECTION','MATERIAL_PRICING','QUALITY_PLAN')
          OR path REGEXP '^/business/(tasks|quality/(finished|plan)|material/pricing)(/|$)'
          OR component REGEXP '^/business/(tasks|quality/(finished|plan)|material/pricing)(/|$)'
          OR CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
              '(^|,)[[:space:]]*((order:task|quality:(finished|plan)|material:pricing|',
              'design:(orderTask|finishedInspection|materialPricing|qualityPlan)):|',
              '(cooperation:(process|material):(adjust|price|approveAdjustment)|cooperation:material:(progress|purchase)|',
              'stock:warning:purchase|supply:(fabricquality|accessoryquality):statistics)[[:space:]]*(,|$))')) AS occupied_keys,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN m.last_id+1 AND m.last_id+85) AS block_size,
       (SELECT COUNT(*) FROM menu WHERE id NOT BETWEEN m.last_id+1 AND m.last_id+85
          AND (parent_id BETWEEN m.last_id+1 AND m.last_id+85 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+85)) AS stray_links,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+85) AS role_grants,
       (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type IN (772,773)) AS role_scopes,
       (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND (resource_code REGEXP '^(orderTask|finishedInspection|materialPricing|qualityPlan)'
          OR (resource_code IN ('cooperationProcess','cooperationMaterial') AND field_code IN (
              'adjustmentReason','contractText','craftName','craftPrice','installmentDate','installmentAmount',
              'installmentNote','adjustmentStatus','adjustmentTime'))
          OR (resource_code='cooperationMaterial' AND field_code IN (
              'issuedQty','returnedQty','receivedQty','purchasedQty','availablePurchaseQty'))
          OR (resource_code REGEXP '^(fabric|accessory)PurchaseLine(Create)?$' AND field_code='processingLineId')
          OR (resource_code='stockWarning' AND field_code IN (
              'transitQuantity','draftQuantity','suggestedQuantity','purchaseHistory'))
          OR (resource_code REGEXP '^supply(Fabric|Accessory)Quality(Create)?$' AND field_code IN (
              'qualityCustomerId','tests','testName','testUnit','testMin','testMax','testValue','testResult',
              'qualityPlanId','qualityPlanName','qualityRequirement','qualityTolerance','qualityDate'))
          OR (resource_code REGEXP '^supplyFabricQuality(Create)?$' AND field_code IN ('dyeLot','shade','deltaE')))) AS role_fields,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+85
          OR (deleted=0 AND (data_scope_type IN (772,773) OR resource_code REGEXP '^(orderTask|finishedInspection|materialPricing|qualityPlan)'
          OR (resource_code IN ('cooperationProcess','cooperationMaterial') AND field_code IN (
              'adjustmentReason','contractText','craftName','craftPrice','installmentDate','installmentAmount',
              'installmentNote','adjustmentStatus','adjustmentTime'))
          OR (resource_code='cooperationMaterial' AND field_code IN (
              'issuedQty','returnedQty','receivedQty','purchasedQty','availablePurchaseQty'))
          OR (resource_code REGEXP '^(fabric|accessory)PurchaseLine(Create)?$' AND field_code='processingLineId')
          OR (resource_code='stockWarning' AND field_code IN (
              'transitQuantity','draftQuantity','suggestedQuantity','purchaseHistory'))
          OR (resource_code REGEXP '^supply(Fabric|Accessory)Quality(Create)?$' AND field_code IN (
              'qualityCustomerId','tests','testName','testUnit','testMin','testMax','testValue','testResult',
              'qualityPlanId','qualityPlanName','qualityRequirement','qualityTolerance','qualityDate'))
          OR (resource_code REGEXP '^supplyFabricQuality(Create)?$' AND field_code IN ('dyeLot','shade','deltaE'))))) AS direct_grants,
       (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP CONCAT(
              '/(openapi|admin)/(order/task|quality/(finished|plan)|material/pricing|',
              'pageFields/(orderTask|finishedInspection|materialPricing|qualityPlan)|',
              'cooperation/(process|material)/([^/]+/)?adjustments|cooperation/material/[^/]+/progress|',
              'order/(fabric|accessory)-purchase/warnings|supply/(Fabric|Accessory)Quality/statistics)(/|$)')) AS application_grants
FROM start_menu m;

-- 3. 新增页面共 4 行。occupied_slots 和 valid_count 均由 0 变为 1。
WITH expected AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(title USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS title,
           CONVERT(root_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS root_no,sort_no,
           CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route
    FROM (VALUES
        ROW('ORDER_TASK','订单任务与审批待办','ORDER_PRODUCTION_ROOT',15,'/business/tasks/list'),
        ROW('FINISHED_INSPECTION','成品检验单','QUALITY_INSPECTION_ROOT',40,'/business/quality/finished/list'),
        ROW('MATERIAL_PRICING','阶梯损耗与采购价','MATERIAL_ROOT',50,'/business/material/pricing/list'),
        ROW('QUALITY_PLAN','品质参数与抽检方案','QUALITY_ROOT',20,'/business/quality/plan/list')
    ) AS items(page_no,title,root_no,sort_no,route)
)
SELECT e.page_no,COUNT(p.id) AS occupied_slots,
       COUNT(CASE WHEN p.menu_no=e.page_no AND p.menu_name=e.title AND p.visible_flag=1 AND p.disabled_flag=0
           AND p.sort=e.sort_no AND p.perms_type=1
           AND ((e.route='' AND p.menu_type=1) OR
                (e.route<>'' AND p.menu_type=2 AND p.path=e.route AND p.component=CONCAT(e.route,'.vue')))
           THEN 1 END) AS valid_count
FROM expected e
LEFT JOIN menu r ON r.menu_no=e.root_no AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
LEFT JOIN menu p ON p.parent_id=r.id AND p.deleted=0 AND p.menu_type IN (1,2)
    AND (p.sort=e.sort_no OR p.menu_name=e.title)
GROUP BY e.page_no ORDER BY e.page_no;

-- 4. 操作点共 81 行。occupied_slots 和 valid_count 均由 0 变为 1。
WITH expected AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(permission_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS permission_code,
           CONVERT(action_name USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS action_name,sort_no
    FROM (VALUES
        ROW('ORDER_TASK','order:task:query','查询',1),
        ROW('ORDER_TASK','order:task:add','新增',2),
        ROW('ORDER_TASK','order:task:update','修改',3),
        ROW('ORDER_TASK','order:task:assign','指派与改派',4),
        ROW('ORDER_TASK','order:task:receive','接收',5),
        ROW('ORDER_TASK','order:task:complete','完成',6),
        ROW('ORDER_TASK','order:task:cancel','撤销',7),
        ROW('ORDER_TASK','order:task:remind','催办',8),
        ROW('ORDER_TASK','order:task:import','导入动态字段',9),
        ROW('ORDER_TASK','order:task:export','导出',10),
        ROW('ORDER_TASK','order:task:history','变更记录',11),
        ROW('ORDER_TASK','design:orderTask:edit','编辑页面',200),
        ROW('ORDER_TASK','design:orderTask:fields','字段管理',201),
        ROW('ORDER_TASK','design:orderTask:layout','布局管理',202),
        ROW('ORDER_TASK','design:orderTask:required','必填管理',203),
        ROW('ORDER_TASK','design:orderTask:buttons','按钮管理',204),
        ROW('ORDER_TASK','design:orderTask:remove','删除动态字段',206),
        ROW('ORDER_TASK','design:orderTask:publish','发布页面',207),
        ROW('ORDER_TASK','design:orderTask:webhook','调用 Webhook',208),
        ROW('FINISHED_INSPECTION','quality:finished:query','查询',1),
        ROW('FINISHED_INSPECTION','quality:finished:add','新增',2),
        ROW('FINISHED_INSPECTION','quality:finished:update','修改',3),
        ROW('FINISHED_INSPECTION','quality:finished:approve','审核',4),
        ROW('FINISHED_INSPECTION','quality:finished:unapprove','反审核',5),
        ROW('FINISHED_INSPECTION','quality:finished:void','作废',6),
        ROW('FINISHED_INSPECTION','quality:finished:recheck','复检',7),
        ROW('FINISHED_INSPECTION','quality:finished:import','导入动态字段',8),
        ROW('FINISHED_INSPECTION','quality:finished:export','导出',9),
        ROW('FINISHED_INSPECTION','quality:finished:history','变更记录',10),
        ROW('FINISHED_INSPECTION','design:finishedInspection:edit','编辑页面',200),
        ROW('FINISHED_INSPECTION','design:finishedInspection:fields','字段管理',201),
        ROW('FINISHED_INSPECTION','design:finishedInspection:layout','布局管理',202),
        ROW('FINISHED_INSPECTION','design:finishedInspection:required','必填管理',203),
        ROW('FINISHED_INSPECTION','design:finishedInspection:buttons','按钮管理',204),
        ROW('FINISHED_INSPECTION','design:finishedInspection:rows','明细列管理',205),
        ROW('FINISHED_INSPECTION','design:finishedInspection:remove','删除动态字段',206),
        ROW('FINISHED_INSPECTION','design:finishedInspection:publish','发布页面',207),
        ROW('FINISHED_INSPECTION','design:finishedInspection:webhook','调用 Webhook',208),
        ROW('MATERIAL_PRICING','material:pricing:query','查询',1),
        ROW('MATERIAL_PRICING','material:pricing:add','新增',2),
        ROW('MATERIAL_PRICING','material:pricing:update','修改',3),
        ROW('MATERIAL_PRICING','material:pricing:approve','审核',4),
        ROW('MATERIAL_PRICING','material:pricing:disable','停用',5),
        ROW('MATERIAL_PRICING','material:pricing:adjust','调价',6),
        ROW('MATERIAL_PRICING','material:pricing:import','导入动态字段',7),
        ROW('MATERIAL_PRICING','material:pricing:export','导出',8),
        ROW('MATERIAL_PRICING','material:pricing:history','历史采购价',9),
        ROW('MATERIAL_PRICING','design:materialPricing:edit','编辑页面',200),
        ROW('MATERIAL_PRICING','design:materialPricing:fields','字段管理',201),
        ROW('MATERIAL_PRICING','design:materialPricing:layout','布局管理',202),
        ROW('MATERIAL_PRICING','design:materialPricing:required','必填管理',203),
        ROW('MATERIAL_PRICING','design:materialPricing:buttons','按钮管理',204),
        ROW('MATERIAL_PRICING','design:materialPricing:remove','删除动态字段',206),
        ROW('MATERIAL_PRICING','design:materialPricing:publish','发布页面',207),
        ROW('MATERIAL_PRICING','design:materialPricing:webhook','调用 Webhook',208),
        ROW('QUALITY_PLAN','quality:plan:query','查询',1),
        ROW('QUALITY_PLAN','quality:plan:add','新增',2),
        ROW('QUALITY_PLAN','quality:plan:update','修改',3),
        ROW('QUALITY_PLAN','quality:plan:publish','发布方案',4),
        ROW('QUALITY_PLAN','quality:plan:import','导入动态字段',5),
        ROW('QUALITY_PLAN','quality:plan:export','导出',6),
        ROW('QUALITY_PLAN','quality:plan:history','变更记录',7),
        ROW('QUALITY_PLAN','design:qualityPlan:edit','编辑页面',200),
        ROW('QUALITY_PLAN','design:qualityPlan:fields','字段管理',201),
        ROW('QUALITY_PLAN','design:qualityPlan:layout','布局管理',202),
        ROW('QUALITY_PLAN','design:qualityPlan:required','必填管理',203),
        ROW('QUALITY_PLAN','design:qualityPlan:buttons','按钮管理',204),
        ROW('QUALITY_PLAN','design:qualityPlan:remove','删除动态字段',206),
        ROW('QUALITY_PLAN','design:qualityPlan:publish','发布页面',207),
        ROW('QUALITY_PLAN','design:qualityPlan:webhook','调用 Webhook',208),
        ROW('COOPERATION_PROCESS','cooperation:process:adjust','提交调整',20),
        ROW('COOPERATION_PROCESS','cooperation:process:price','工序调价及费用',21),
        ROW('COOPERATION_PROCESS','cooperation:process:approveAdjustment','审核及驳回调整',22),
        ROW('COOPERATION_MATERIAL','cooperation:material:adjust','提交调整',20),
        ROW('COOPERATION_MATERIAL','cooperation:material:price','工序调价及费用',21),
        ROW('COOPERATION_MATERIAL','cooperation:material:approveAdjustment','审核及驳回调整',22),
        ROW('COOPERATION_MATERIAL','cooperation:material:progress','加工进度',23),
        ROW('COOPERATION_MATERIAL','cooperation:material:purchase','转采购',24),
        ROW('STOCK_WARNING','stock:warning:purchase','预警转采购',20),
        ROW('SUPPLY_FABRIC_QUALITY','supply:fabricquality:statistics','检验统计',20),
        ROW('SUPPLY_ACCESSORY_QUALITY','supply:accessoryquality:statistics','检验统计',20)
    ) AS items(page_no,permission_code,action_name,sort_no)
)
SELECT e.page_no,e.permission_code,e.action_name,COUNT(a.id) AS occupied_slots,
       COUNT(CASE WHEN a.context_menu_id=p.id AND a.menu_type=3 AND a.perms_type=1
           AND a.visible_flag=1 AND a.disabled_flag=0
           AND a.api_perms=e.permission_code AND a.web_perms=e.permission_code
           AND a.menu_name=e.action_name AND a.sort=e.sort_no THEN 1 END) AS valid_count
FROM expected e
LEFT JOIN menu p ON p.menu_no=e.page_no AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0
LEFT JOIN menu a ON a.parent_id=p.id AND a.deleted=0 AND (a.menu_name=e.action_name OR a.sort=e.sort_no)
GROUP BY e.page_no,e.permission_code,e.action_name,e.sort_no
ORDER BY e.page_no,e.sort_no;

-- 5. 新布局共 4 行，occupied_slots 和 valid_count 均由 0 变为 1。上线后允许通过页面设计按需调整。
WITH expected AS (
    SELECT CONVERT(resource_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS resource_code
    FROM (VALUES
        ROW('orderTask'),
        ROW('finishedInspection'),
        ROW('materialPricing'),
        ROW('qualityPlan')
    ) AS items(resource_code)
)
SELECT e.resource_code,COUNT(d.id) AS occupied_slots,
       COUNT(CASE WHEN d.revision=0 AND d.layout_text='{"fields":[],"actions":[]}' THEN 1 END) AS valid_count
FROM expected e LEFT JOIN support_page_design d ON d.resource_code=e.resource_code
GROUP BY e.resource_code ORDER BY e.resource_code;
