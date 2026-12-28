-- V20261228.49、.50 只读核对，停写备份后、恢复服务前各执行一遍。任一项不符停止并复核，勿重复插入。
-- 1. 既有目录共 6 行，active_parents 始终为 1。
WITH expected AS (
    SELECT CONVERT(parent_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS parent_no FROM (VALUES
        ROW('SUPPLY_BOM_ROOT'),
        ROW('MATERIAL_FABRIC_ROOT'),
        ROW('MATERIAL_ACCESSORY_ROOT'),
        ROW('FINANCE_PAYABLE_ROOT'),
        ROW('MATERIAL_STOCK_ROOT'),
        ROW('BASIC_ROOT')
    ) AS items(parent_no)
)
SELECT e.parent_no,COUNT(p.id) AS active_parents
FROM expected e LEFT JOIN menu p ON p.menu_no=e.parent_no AND p.menu_type=1
    AND p.visible_flag=1 AND p.disabled_flag=0 AND p.deleted=0
GROUP BY e.parent_no ORDER BY e.parent_no;

-- 2. 既有生产订单转单操作，transfer_actions 始终为 1。
SELECT COUNT(*) AS transfer_actions
FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
WHERE p.menu_no='PRODUCTION_ORDER' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0
    AND a.menu_type=3 AND a.perms_type=1 AND a.deleted=0 AND a.disabled_flag=0
    AND a.api_perms='order:productionorder:transfer' AND a.web_perms='order:productionorder:transfer';

-- 3. occupied_keys 和 block_size 从 0 变为 123。孤立关联、历史授权冲突数须始终为 0，另外比对原授权表与备份。
WITH start_menu AS (
    SELECT COALESCE(MIN(CASE WHEN menu_no='DATA_CENTER_ROOT' THEN id END)-1,MAX(id),0) AS last_id FROM menu
)
SELECT m.last_id+1 AS first_id,m.last_id+123 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE menu_no IN ('DATA_CENTER_ROOT','DATA_MATERIAL_REPORT_ROOT','MPS_ORDER','NOTICE_FABRIC','NOTICE_ACCESSORY','FINANCE_PREPAYMENT','PURCHASE_PROGRESS','STOCK_MATERIAL_MONTH','BASIC_WORKDAY')
               OR path REGEXP '^/business/(mps/order|notice/(fabric|accessory)|finance/prepayment|progress|stock/material-month|workday)(/|$)'
               OR component REGEXP '^/business/(mps/order|notice/(fabric|accessory)|finance/prepayment|progress|stock/material-month|workday)(/|$)'
               OR CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
                   '(^|,)[[:space:]]*(mps:order|notice:(fabric|accessory)|finance:prepayment|order:purchaseprogress|',
                   'stock:materialMonth|basic:workday|design:(mpsOrder|noticeFabric|noticeAccessory|financePrepayment|workday)):')) AS occupied_keys,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN m.last_id+1 AND m.last_id+123) AS block_size,
       (SELECT COUNT(*) FROM menu WHERE id NOT BETWEEN m.last_id+1 AND m.last_id+123
           AND (parent_id BETWEEN m.last_id+1 AND m.last_id+123 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+123)) AS stray_links,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+123) AS role_grants,
       (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type IN (768,769,770,771)) AS role_scopes,
       (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND resource_code REGEXP '^(mpsOrder|noticeFabric|noticeAccessory|financePrepayment|workday|purchaseProgress|purchaseTrace|stockMaterialMonth)') AS role_fields,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+123 OR (deleted=0 AND (data_scope_type IN (768,769,770,771) OR resource_code REGEXP '^(mpsOrder|noticeFabric|noticeAccessory|financePrepayment|workday|purchaseProgress|purchaseTrace|stockMaterialMonth)'))) AS direct_grants,
       (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP '/(openapi|admin)/(mps/order|notice/(fabric|accessory)|finance/prepayment|order/purchase-progress|stock/material-month|workday|pageFields/(mpsOrder|noticeFabric|noticeAccessory|financePrepayment|workday))(/|$)') AS application_grants
FROM start_menu m;

-- 4. 目录和页面共 9 行。valid_count 和 occupied_slots 均从 0 变为 1，原目录、同级名称及排序位置不得冲突。
WITH expected AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(title USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS title,
           CONVERT(root_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS root_no,sort_no,
           CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route
    FROM (VALUES
        ROW('DATA_CENTER_ROOT','数据中心','',55,''),
        ROW('DATA_MATERIAL_REPORT_ROOT','物料报表','DATA_CENTER_ROOT',10,''),
        ROW('MPS_ORDER','生产制单','SUPPLY_BOM_ROOT',5,'/business/mps/order/list'),
        ROW('NOTICE_FABRIC','面料领料通知单','MATERIAL_FABRIC_ROOT',50,'/business/notice/fabric/list'),
        ROW('NOTICE_ACCESSORY','辅料领料通知单','MATERIAL_ACCESSORY_ROOT',40,'/business/notice/accessory/list'),
        ROW('FINANCE_PREPAYMENT','预付款单','FINANCE_PAYABLE_ROOT',55,'/business/finance/prepayment/list'),
        ROW('PURCHASE_PROGRESS','采购明细进度报表','DATA_MATERIAL_REPORT_ROOT',10,'/business/progress/list'),
        ROW('STOCK_MATERIAL_MONTH','物料月结报表','MATERIAL_STOCK_ROOT',35,'/business/stock/material-month/list'),
        ROW('BASIC_WORKDAY','年月周工作日历','BASIC_ROOT',170,'/business/workday/list')
    ) AS items(page_no,title,root_no,sort_no,route)
)
SELECT e.page_no,COUNT(p.id) AS occupied_slots,
       COUNT(CASE WHEN p.menu_no=e.page_no AND p.menu_name=e.title AND p.visible_flag=1 AND p.disabled_flag=0
           AND p.sort=e.sort_no AND p.perms_type=1
           AND ((e.route='' AND p.menu_type=1) OR
                (e.route<>'' AND p.menu_type=2 AND p.path=e.route AND p.component=CONCAT(e.route,'.vue')))
           THEN 1 END) AS valid_count
FROM expected e
LEFT JOIN menu r ON r.menu_no=e.root_no AND e.root_no<>'' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0
LEFT JOIN menu p ON p.parent_id=IF(e.root_no='',0,r.id) AND p.deleted=0 AND p.menu_type IN (1,2)
    AND (p.sort=e.sort_no OR p.menu_name=e.title)
GROUP BY e.page_no ORDER BY e.page_no;

-- 5. 每个操作均绑定指定页面，前后端权限码一致。共 114 行，valid_count 从 0 变为 1。
WITH expected AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(permission_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS permission_code,
           CONVERT(action_name USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS action_name,sort_no
    FROM (VALUES
        ROW('MPS_ORDER','mps:order:query','查询',1),
        ROW('MPS_ORDER','mps:order:add','新建',2),
        ROW('MPS_ORDER','mps:order:update','编辑',3),
        ROW('MPS_ORDER','mps:order:approve','审核',4),
        ROW('MPS_ORDER','mps:order:unapprove','反审核',5),
        ROW('MPS_ORDER','mps:order:void','作废',6),
        ROW('MPS_ORDER','mps:order:delete','删除',7),
        ROW('MPS_ORDER','mps:order:transfer','承接生产订单',8),
        ROW('MPS_ORDER','mps:order:import','导入动态字段',9),
        ROW('MPS_ORDER','mps:order:export','导出',10),
        ROW('MPS_ORDER','mps:order:history','变更记录',11),
        ROW('MPS_ORDER','design:mpsOrder:edit','编辑页面',200),
        ROW('MPS_ORDER','design:mpsOrder:fields','字段管理',201),
        ROW('MPS_ORDER','design:mpsOrder:layout','布局管理',202),
        ROW('MPS_ORDER','design:mpsOrder:required','必填管理',203),
        ROW('MPS_ORDER','design:mpsOrder:buttons','按钮管理',204),
        ROW('MPS_ORDER','design:mpsOrder:rows','明细列管理',205),
        ROW('MPS_ORDER','design:mpsOrder:remove','删除动态字段',206),
        ROW('MPS_ORDER','design:mpsOrder:publish','发布页面',207),
        ROW('MPS_ORDER','design:mpsOrder:webhook','调用 Webhook',208),
        ROW('NOTICE_FABRIC','notice:fabric:query','查询',1),
        ROW('NOTICE_FABRIC','notice:fabric:add','新建',2),
        ROW('NOTICE_FABRIC','notice:fabric:update','编辑',3),
        ROW('NOTICE_FABRIC','notice:fabric:approve','审核',4),
        ROW('NOTICE_FABRIC','notice:fabric:unapprove','反审核',5),
        ROW('NOTICE_FABRIC','notice:fabric:void','作废',6),
        ROW('NOTICE_FABRIC','notice:fabric:delete','删除',7),
        ROW('NOTICE_FABRIC','notice:fabric:allocate','配库',8),
        ROW('NOTICE_FABRIC','notice:fabric:release','取消配库',9),
        ROW('NOTICE_FABRIC','notice:fabric:transfer','转领料',10),
        ROW('NOTICE_FABRIC','notice:fabric:import','导入',11),
        ROW('NOTICE_FABRIC','notice:fabric:export','导出',12),
        ROW('NOTICE_FABRIC','notice:fabric:history','变更记录',13),
        ROW('NOTICE_FABRIC','design:noticeFabric:edit','编辑页面',200),
        ROW('NOTICE_FABRIC','design:noticeFabric:fields','字段管理',201),
        ROW('NOTICE_FABRIC','design:noticeFabric:layout','布局管理',202),
        ROW('NOTICE_FABRIC','design:noticeFabric:required','必填管理',203),
        ROW('NOTICE_FABRIC','design:noticeFabric:buttons','按钮管理',204),
        ROW('NOTICE_FABRIC','design:noticeFabric:rows','明细列管理',205),
        ROW('NOTICE_FABRIC','design:noticeFabric:remove','删除动态字段',206),
        ROW('NOTICE_FABRIC','design:noticeFabric:publish','发布页面',207),
        ROW('NOTICE_FABRIC','design:noticeFabric:webhook','调用 Webhook',208),
        ROW('NOTICE_ACCESSORY','notice:accessory:query','查询',1),
        ROW('NOTICE_ACCESSORY','notice:accessory:add','新建',2),
        ROW('NOTICE_ACCESSORY','notice:accessory:update','编辑',3),
        ROW('NOTICE_ACCESSORY','notice:accessory:approve','审核',4),
        ROW('NOTICE_ACCESSORY','notice:accessory:unapprove','反审核',5),
        ROW('NOTICE_ACCESSORY','notice:accessory:void','作废',6),
        ROW('NOTICE_ACCESSORY','notice:accessory:delete','删除',7),
        ROW('NOTICE_ACCESSORY','notice:accessory:allocate','配库',8),
        ROW('NOTICE_ACCESSORY','notice:accessory:release','取消配库',9),
        ROW('NOTICE_ACCESSORY','notice:accessory:transfer','转领料',10),
        ROW('NOTICE_ACCESSORY','notice:accessory:import','导入',11),
        ROW('NOTICE_ACCESSORY','notice:accessory:export','导出',12),
        ROW('NOTICE_ACCESSORY','notice:accessory:history','变更记录',13),
        ROW('NOTICE_ACCESSORY','design:noticeAccessory:edit','编辑页面',200),
        ROW('NOTICE_ACCESSORY','design:noticeAccessory:fields','字段管理',201),
        ROW('NOTICE_ACCESSORY','design:noticeAccessory:layout','布局管理',202),
        ROW('NOTICE_ACCESSORY','design:noticeAccessory:required','必填管理',203),
        ROW('NOTICE_ACCESSORY','design:noticeAccessory:buttons','按钮管理',204),
        ROW('NOTICE_ACCESSORY','design:noticeAccessory:rows','明细列管理',205),
        ROW('NOTICE_ACCESSORY','design:noticeAccessory:remove','删除动态字段',206),
        ROW('NOTICE_ACCESSORY','design:noticeAccessory:publish','发布页面',207),
        ROW('NOTICE_ACCESSORY','design:noticeAccessory:webhook','调用 Webhook',208),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:query','查询',1),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:add','新建',2),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:update','编辑',3),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:approve','审核',4),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:unapprove','反审核',5),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:post','过账',6),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:reverse','冲销',7),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:void','作废',8),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:import','导入',9),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:export','导出',10),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:source','选择来源',11),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:matchQuery','查询核销',12),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:matchAdd','新增核销',13),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:matchUpdate','修改核销',14),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:matchConfirm','确认核销',15),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:matchWithdraw','撤回核销',16),
        ROW('FINANCE_PREPAYMENT','finance:prepayment:matchVoid','作废核销',17),
        ROW('FINANCE_PREPAYMENT','design:financePrepayment:edit','编辑页面',200),
        ROW('FINANCE_PREPAYMENT','design:financePrepayment:fields','字段管理',201),
        ROW('FINANCE_PREPAYMENT','design:financePrepayment:layout','布局管理',202),
        ROW('FINANCE_PREPAYMENT','design:financePrepayment:required','必填管理',203),
        ROW('FINANCE_PREPAYMENT','design:financePrepayment:buttons','按钮管理',204),
        ROW('FINANCE_PREPAYMENT','design:financePrepayment:rows','明细列管理',205),
        ROW('FINANCE_PREPAYMENT','design:financePrepayment:remove','删除动态字段',206),
        ROW('FINANCE_PREPAYMENT','design:financePrepayment:publish','发布页面',207),
        ROW('FINANCE_PREPAYMENT','design:financePrepayment:webhook','调用 Webhook',208),
        ROW('PURCHASE_PROGRESS','order:purchaseprogress:query','查询',1),
        ROW('PURCHASE_PROGRESS','order:purchaseprogress:export','导出',2),
        ROW('PURCHASE_PROGRESS','order:purchaseprogress:remark','修改备注',3),
        ROW('PURCHASE_PROGRESS','order:purchaseprogress:review','复核',4),
        ROW('PURCHASE_PROGRESS','order:purchaseprogress:unreview','撤销复核',5),
        ROW('PURCHASE_PROGRESS','order:purchaseprogress:history','变更记录',6),
        ROW('STOCK_MATERIAL_MONTH','stock:materialMonth:query','查询与试算',1),
        ROW('STOCK_MATERIAL_MONTH','stock:materialMonth:export','导出',2),
        ROW('STOCK_MATERIAL_MONTH','stock:materialMonth:close','月结',3),
        ROW('STOCK_MATERIAL_MONTH','stock:materialMonth:reopen','反月结',4),
        ROW('BASIC_WORKDAY','basic:workday:query','查询',1),
        ROW('BASIC_WORKDAY','basic:workday:generate','生成日历',2),
        ROW('BASIC_WORKDAY','basic:workday:update','编辑',3),
        ROW('BASIC_WORKDAY','basic:workday:import','导入动态字段',4),
        ROW('BASIC_WORKDAY','basic:workday:export','导出',5),
        ROW('BASIC_WORKDAY','basic:workday:changeLog','变更记录',6),
        ROW('BASIC_WORKDAY','design:workday:edit','编辑页面',200),
        ROW('BASIC_WORKDAY','design:workday:fields','字段管理',201),
        ROW('BASIC_WORKDAY','design:workday:layout','布局管理',202),
        ROW('BASIC_WORKDAY','design:workday:required','必填管理',203),
        ROW('BASIC_WORKDAY','design:workday:buttons','按钮管理',204),
        ROW('BASIC_WORKDAY','design:workday:remove','删除动态字段',206),
        ROW('BASIC_WORKDAY','design:workday:publish','发布页面',207),
        ROW('BASIC_WORKDAY','design:workday:webhook','调用 Webhook',208)
    ) AS items(page_no,permission_code,action_name,sort_no)
)
SELECT e.page_no,e.permission_code,e.action_name,COUNT(a.id) AS valid_count
FROM expected e
LEFT JOIN menu p ON p.menu_no=e.page_no AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0
LEFT JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id AND a.menu_type=3 AND a.perms_type=1
    AND a.visible_flag=1 AND a.disabled_flag=0 AND a.deleted=0
    AND a.api_perms=e.permission_code AND a.web_perms=e.permission_code
    AND a.menu_name=e.action_name AND a.sort=e.sort_no
GROUP BY e.page_no,e.permission_code,e.action_name,e.sort_no
ORDER BY e.page_no,e.sort_no;

-- 6. 五张独立布局，layout_count 和 fresh_count 均从 0 变为 1。仅在首次发布前核对初始内容。
WITH expected AS (
    SELECT CONVERT(resource_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS resource_code FROM (VALUES
        ROW('mpsOrder'),
        ROW('noticeFabric'),
        ROW('noticeAccessory'),
        ROW('financePrepayment'),
        ROW('workday')
    ) AS items(resource_code)
)
SELECT e.resource_code,COUNT(d.id) AS layout_count,
       COUNT(CASE WHEN d.revision=0 AND d.layout_text='{"fields":[],"actions":[]}' THEN 1 END) AS fresh_count
FROM expected e LEFT JOIN support_page_design d ON d.resource_code=e.resource_code
GROUP BY e.resource_code ORDER BY e.resource_code;
