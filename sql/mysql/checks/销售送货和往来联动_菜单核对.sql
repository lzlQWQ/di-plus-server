-- V20261228.40 只读核对。停写后、恢复服务前各执行一遍。数量不符立即停止并对照备份与已执行版本。
-- 1. 既有 9 个上级，全程每行只有 1 个有效节点。
WITH expected AS (
    SELECT CONVERT(parent_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS parent_no,kind FROM (VALUES
        ROW('ORDER_ROOT',1),
        ROW('SUPPLY_RECEIPT_ROOT',1),
        ROW('SUPPLY_SETTLEMENT_ROOT',1),
        ROW('STOCK_ALLOCATE',2),
        ROW('SAMPLE_QUOTE',2),
        ROW('SAMPLE_SCHEDULE',2),
        ROW('SAMPLE_REVIEW',2),
        ROW('SAMPLE_LOAN',2),
        ROW('PRODUCT_ITEM',2)
    ) AS items(parent_no,kind)
)
SELECT e.parent_no,COUNT(p.id) AS active_parents
FROM expected e LEFT JOIN menu p ON p.menu_no=e.parent_no AND p.menu_type=e.kind AND p.disabled_flag=0 AND p.deleted=0
GROUP BY e.parent_no ORDER BY e.parent_no;

-- 2. 核对新功能占用的业务键与编号。occupied_keys 和 block_size 从 0 变为 160，原角色、个人及应用的命中数须始终为 0。
-- 另将原授权全表与备份比对。应用授权兼查历史 /admin/ 路由。新增功能上线后需单独授权。
WITH start_menu AS (
    SELECT COALESCE(MIN(CASE WHEN menu_no='SALES_ORDER' THEN id END)-1,MAX(id),0) AS last_id FROM menu
)
SELECT m.last_id+1 AS first_id,m.last_id+160 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE menu_no IN ('SALES_ORDER','SUPPLY_FABRIC_DELIVERY','SUPPLY_ACCESSORY_DELIVERY','FINANCE_PAYABLESTATEMENT','FINANCE_PAYOUT','FINANCE_RECEIVABLESTATEMENT','FINANCE_RECEIPT')
               OR path REGEXP '^/business/(sales/order|supply/(fabric-delivery|accessory-delivery)|finance/(payablestatement|payout|receivablestatement|receipt))(/|$)'
               OR component REGEXP '^/business/(sales/order|supply/(fabric-delivery|accessory-delivery)|finance/(payablestatement|payout|receivablestatement|receipt))(/|$)'
               OR CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
                   '(^|,)[[:space:]]*(',
                   '(sales:order|supply:(fabricdelivery|accessorydelivery)|finance:(payablestatement|payout|receivablestatement|receipt)|',
                   'design:(salesOrder|supply(Fabric|Accessory)Delivery|finance(Payablestatement|Payout|Receivablestatement|Receipt))):|',
                   '(stock:allocate:transfer|sample:(quote:(batchCreate|transferPrice)|schedule:plan|review:dispatch|loan:scan)|',
                   'product:item:(gradeApprove|gradeRevoke|fillApprove|fillRevoke|boxApprove|boxRevoke|boxCopy))[[:space:]]*(,|$))')) AS occupied_keys,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN m.last_id+1 AND m.last_id+160) AS block_size,
       (SELECT COUNT(*) FROM menu WHERE id NOT BETWEEN m.last_id+1 AND m.last_id+160
           AND (parent_id BETWEEN m.last_id+1 AND m.last_id+160 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+160)) AS stray_links,
       (SELECT COUNT(*) FROM role_menu WHERE deleted=0 AND menu_id BETWEEN m.last_id+1 AND m.last_id+160) AS role_grants,
       (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type IN (760,761,762,764,765,766,767)) AS role_scopes,
       (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND resource_code REGEXP '^(salesOrder|supply(Fabric|Accessory)Delivery|finance(Payablestatement|Payout|Receivablestatement|Receipt))') AS role_fields,
       (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND (menu_id BETWEEN m.last_id+1 AND m.last_id+160 OR data_scope_type IN (760,761,762,764,765,766,767) OR resource_code REGEXP '^(salesOrder|supply(Fabric|Accessory)Delivery|finance(Payablestatement|Payout|Receivablestatement|Receipt))')) AS direct_grants,
       (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP '/(openapi|admin)/(sales/order|supply/(FabricDelivery|AccessoryDelivery)|finance/(payablestatement|payout|receivablestatement|receipt)|pageFields/(salesOrder|supply(Fabric|Accessory)Delivery|finance(Payablestatement|Payout|Receivablestatement|Receipt)))(/|$)') AS application_grants
FROM start_menu m;

-- 3. 每个新菜单的编码、名称、路由、组件和父目录同时验证。共 7 行，valid_count 从 0 变为 1。
WITH expected AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,CONVERT(title USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS title,
           CONVERT(root_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS root_no,sort_no,CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route
    FROM (VALUES
        ROW('SALES_ORDER','销售订单','ORDER_ROOT',5,'/business/sales/order/list'),
        ROW('SUPPLY_FABRIC_DELIVERY','面料送货单','SUPPLY_RECEIPT_ROOT',5,'/business/supply/fabric-delivery/list'),
        ROW('SUPPLY_ACCESSORY_DELIVERY','辅料送货单','SUPPLY_RECEIPT_ROOT',6,'/business/supply/accessory-delivery/list'),
        ROW('FINANCE_PAYABLESTATEMENT','应付对账单','SUPPLY_SETTLEMENT_ROOT',61,'/business/finance/payablestatement/list'),
        ROW('FINANCE_PAYOUT','付款单','SUPPLY_SETTLEMENT_ROOT',62,'/business/finance/payout/list'),
        ROW('FINANCE_RECEIVABLESTATEMENT','应收对账单','SUPPLY_SETTLEMENT_ROOT',91,'/business/finance/receivablestatement/list'),
        ROW('FINANCE_RECEIPT','收款单','SUPPLY_SETTLEMENT_ROOT',92,'/business/finance/receipt/list')
    ) AS items(page_no,title,root_no,sort_no,route)
)
SELECT e.page_no,COUNT(p.id) AS valid_count
FROM expected e
LEFT JOIN menu r ON r.menu_no=e.root_no AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0
LEFT JOIN menu p ON p.menu_no=e.page_no AND p.parent_id=r.id AND p.menu_type=2 AND p.visible_flag=1
    AND p.deleted=0 AND p.disabled_flag=0 AND p.sort=e.sort_no AND p.menu_name=e.title AND p.perms_type=1
    AND p.path=e.route AND p.component=CONCAT(e.route,'.vue')
GROUP BY e.page_no ORDER BY e.page_no;

-- 4. 共 153 行，valid_count 从 0 变为 1。每个操作都绑定目标页面，前端与后端使用同一权限码。
WITH expected AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,CONVERT(permission_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS permission_code,
           CONVERT(action_name USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS action_name,sort_no
    FROM (VALUES
        ROW('SALES_ORDER','sales:order:query','查询',1),
        ROW('SALES_ORDER','sales:order:add','新建',2),
        ROW('SALES_ORDER','sales:order:update','编辑',3),
        ROW('SALES_ORDER','sales:order:approve','审核',4),
        ROW('SALES_ORDER','sales:order:unapprove','反审核',5),
        ROW('SALES_ORDER','sales:order:close','关闭未配余量',6),
        ROW('SALES_ORDER','sales:order:reopen','恢复配货',7),
        ROW('SALES_ORDER','sales:order:void','作废',8),
        ROW('SALES_ORDER','sales:order:transfer','转配货',9),
        ROW('SALES_ORDER','sales:order:import','导入',10),
        ROW('SALES_ORDER','sales:order:export','导出',11),
        ROW('SALES_ORDER','design:salesOrder:edit','编辑页面',200),
        ROW('SALES_ORDER','design:salesOrder:fields','字段管理',201),
        ROW('SALES_ORDER','design:salesOrder:layout','布局管理',202),
        ROW('SALES_ORDER','design:salesOrder:required','必填管理',203),
        ROW('SALES_ORDER','design:salesOrder:buttons','按钮管理',204),
        ROW('SALES_ORDER','design:salesOrder:rows','明细列管理',205),
        ROW('SALES_ORDER','design:salesOrder:remove','删除动态字段',206),
        ROW('SALES_ORDER','design:salesOrder:publish','发布页面',207),
        ROW('SALES_ORDER','design:salesOrder:webhook','调用 Webhook',208),
        ROW('SUPPLY_FABRIC_DELIVERY','supply:fabricdelivery:query','查询',1),
        ROW('SUPPLY_FABRIC_DELIVERY','supply:fabricdelivery:add','新建',2),
        ROW('SUPPLY_FABRIC_DELIVERY','supply:fabricdelivery:update','编辑',3),
        ROW('SUPPLY_FABRIC_DELIVERY','supply:fabricdelivery:approve','审核',4),
        ROW('SUPPLY_FABRIC_DELIVERY','supply:fabricdelivery:reverse','冲销',5),
        ROW('SUPPLY_FABRIC_DELIVERY','supply:fabricdelivery:void','作废',6),
        ROW('SUPPLY_FABRIC_DELIVERY','supply:fabricdelivery:transfer','转采购收货',7),
        ROW('SUPPLY_FABRIC_DELIVERY','supply:fabricdelivery:import','导入',8),
        ROW('SUPPLY_FABRIC_DELIVERY','supply:fabricdelivery:export','导出',9),
        ROW('SUPPLY_FABRIC_DELIVERY','design:supplyFabricDelivery:edit','编辑页面',200),
        ROW('SUPPLY_FABRIC_DELIVERY','design:supplyFabricDelivery:fields','字段管理',201),
        ROW('SUPPLY_FABRIC_DELIVERY','design:supplyFabricDelivery:layout','布局管理',202),
        ROW('SUPPLY_FABRIC_DELIVERY','design:supplyFabricDelivery:required','必填管理',203),
        ROW('SUPPLY_FABRIC_DELIVERY','design:supplyFabricDelivery:buttons','按钮管理',204),
        ROW('SUPPLY_FABRIC_DELIVERY','design:supplyFabricDelivery:remove','删除动态字段',206),
        ROW('SUPPLY_FABRIC_DELIVERY','design:supplyFabricDelivery:publish','发布页面',207),
        ROW('SUPPLY_FABRIC_DELIVERY','design:supplyFabricDelivery:webhook','调用 Webhook',208),
        ROW('SUPPLY_ACCESSORY_DELIVERY','supply:accessorydelivery:query','查询',1),
        ROW('SUPPLY_ACCESSORY_DELIVERY','supply:accessorydelivery:add','新建',2),
        ROW('SUPPLY_ACCESSORY_DELIVERY','supply:accessorydelivery:update','编辑',3),
        ROW('SUPPLY_ACCESSORY_DELIVERY','supply:accessorydelivery:approve','审核',4),
        ROW('SUPPLY_ACCESSORY_DELIVERY','supply:accessorydelivery:reverse','冲销',5),
        ROW('SUPPLY_ACCESSORY_DELIVERY','supply:accessorydelivery:void','作废',6),
        ROW('SUPPLY_ACCESSORY_DELIVERY','supply:accessorydelivery:transfer','转采购收货',7),
        ROW('SUPPLY_ACCESSORY_DELIVERY','supply:accessorydelivery:import','导入',8),
        ROW('SUPPLY_ACCESSORY_DELIVERY','supply:accessorydelivery:export','导出',9),
        ROW('SUPPLY_ACCESSORY_DELIVERY','design:supplyAccessoryDelivery:edit','编辑页面',200),
        ROW('SUPPLY_ACCESSORY_DELIVERY','design:supplyAccessoryDelivery:fields','字段管理',201),
        ROW('SUPPLY_ACCESSORY_DELIVERY','design:supplyAccessoryDelivery:layout','布局管理',202),
        ROW('SUPPLY_ACCESSORY_DELIVERY','design:supplyAccessoryDelivery:required','必填管理',203),
        ROW('SUPPLY_ACCESSORY_DELIVERY','design:supplyAccessoryDelivery:buttons','按钮管理',204),
        ROW('SUPPLY_ACCESSORY_DELIVERY','design:supplyAccessoryDelivery:remove','删除动态字段',206),
        ROW('SUPPLY_ACCESSORY_DELIVERY','design:supplyAccessoryDelivery:publish','发布页面',207),
        ROW('SUPPLY_ACCESSORY_DELIVERY','design:supplyAccessoryDelivery:webhook','调用 Webhook',208),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:query','查询',1),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:add','新建',2),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:update','编辑',3),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:approve','审核',4),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:unapprove','反审核',5),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:post','过账',6),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:reverse','冲销',7),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:void','作废',8),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:import','导入',9),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:export','导出',10),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:source','选择来源',11),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:settle','结算',12),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:unsettle','撤销结算',13),
        ROW('FINANCE_PAYABLESTATEMENT','finance:payablestatement:matchQuery','查询核销',14),
        ROW('FINANCE_PAYABLESTATEMENT','design:financePayablestatement:edit','编辑页面',200),
        ROW('FINANCE_PAYABLESTATEMENT','design:financePayablestatement:fields','字段管理',201),
        ROW('FINANCE_PAYABLESTATEMENT','design:financePayablestatement:layout','布局管理',202),
        ROW('FINANCE_PAYABLESTATEMENT','design:financePayablestatement:required','必填管理',203),
        ROW('FINANCE_PAYABLESTATEMENT','design:financePayablestatement:buttons','按钮管理',204),
        ROW('FINANCE_PAYABLESTATEMENT','design:financePayablestatement:rows','明细列管理',205),
        ROW('FINANCE_PAYABLESTATEMENT','design:financePayablestatement:remove','删除动态字段',206),
        ROW('FINANCE_PAYABLESTATEMENT','design:financePayablestatement:publish','发布页面',207),
        ROW('FINANCE_PAYABLESTATEMENT','design:financePayablestatement:webhook','调用 Webhook',208),
        ROW('FINANCE_PAYOUT','finance:payout:query','查询',1),
        ROW('FINANCE_PAYOUT','finance:payout:add','新建',2),
        ROW('FINANCE_PAYOUT','finance:payout:update','编辑',3),
        ROW('FINANCE_PAYOUT','finance:payout:approve','审核',4),
        ROW('FINANCE_PAYOUT','finance:payout:unapprove','反审核',5),
        ROW('FINANCE_PAYOUT','finance:payout:post','过账',6),
        ROW('FINANCE_PAYOUT','finance:payout:reverse','冲销',7),
        ROW('FINANCE_PAYOUT','finance:payout:void','作废',8),
        ROW('FINANCE_PAYOUT','finance:payout:import','导入',9),
        ROW('FINANCE_PAYOUT','finance:payout:export','导出',10),
        ROW('FINANCE_PAYOUT','finance:payout:source','选择来源',11),
        ROW('FINANCE_PAYOUT','design:financePayout:edit','编辑页面',200),
        ROW('FINANCE_PAYOUT','design:financePayout:fields','字段管理',201),
        ROW('FINANCE_PAYOUT','design:financePayout:layout','布局管理',202),
        ROW('FINANCE_PAYOUT','design:financePayout:required','必填管理',203),
        ROW('FINANCE_PAYOUT','design:financePayout:buttons','按钮管理',204),
        ROW('FINANCE_PAYOUT','design:financePayout:rows','明细列管理',205),
        ROW('FINANCE_PAYOUT','design:financePayout:remove','删除动态字段',206),
        ROW('FINANCE_PAYOUT','design:financePayout:publish','发布页面',207),
        ROW('FINANCE_PAYOUT','design:financePayout:webhook','调用 Webhook',208),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:query','查询',1),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:add','新建',2),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:update','编辑',3),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:approve','审核',4),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:unapprove','反审核',5),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:post','过账',6),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:reverse','冲销',7),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:void','作废',8),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:import','导入',9),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:export','导出',10),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:source','选择来源',11),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:settle','结算',12),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:unsettle','撤销结算',13),
        ROW('FINANCE_RECEIVABLESTATEMENT','finance:receivablestatement:matchQuery','查询核销',14),
        ROW('FINANCE_RECEIVABLESTATEMENT','design:financeReceivablestatement:edit','编辑页面',200),
        ROW('FINANCE_RECEIVABLESTATEMENT','design:financeReceivablestatement:fields','字段管理',201),
        ROW('FINANCE_RECEIVABLESTATEMENT','design:financeReceivablestatement:layout','布局管理',202),
        ROW('FINANCE_RECEIVABLESTATEMENT','design:financeReceivablestatement:required','必填管理',203),
        ROW('FINANCE_RECEIVABLESTATEMENT','design:financeReceivablestatement:buttons','按钮管理',204),
        ROW('FINANCE_RECEIVABLESTATEMENT','design:financeReceivablestatement:rows','明细列管理',205),
        ROW('FINANCE_RECEIVABLESTATEMENT','design:financeReceivablestatement:remove','删除动态字段',206),
        ROW('FINANCE_RECEIVABLESTATEMENT','design:financeReceivablestatement:publish','发布页面',207),
        ROW('FINANCE_RECEIVABLESTATEMENT','design:financeReceivablestatement:webhook','调用 Webhook',208),
        ROW('FINANCE_RECEIPT','finance:receipt:query','查询',1),
        ROW('FINANCE_RECEIPT','finance:receipt:add','新建',2),
        ROW('FINANCE_RECEIPT','finance:receipt:update','编辑',3),
        ROW('FINANCE_RECEIPT','finance:receipt:approve','审核',4),
        ROW('FINANCE_RECEIPT','finance:receipt:unapprove','反审核',5),
        ROW('FINANCE_RECEIPT','finance:receipt:post','过账',6),
        ROW('FINANCE_RECEIPT','finance:receipt:reverse','冲销',7),
        ROW('FINANCE_RECEIPT','finance:receipt:void','作废',8),
        ROW('FINANCE_RECEIPT','finance:receipt:import','导入',9),
        ROW('FINANCE_RECEIPT','finance:receipt:export','导出',10),
        ROW('FINANCE_RECEIPT','finance:receipt:source','选择来源',11),
        ROW('FINANCE_RECEIPT','design:financeReceipt:edit','编辑页面',200),
        ROW('FINANCE_RECEIPT','design:financeReceipt:fields','字段管理',201),
        ROW('FINANCE_RECEIPT','design:financeReceipt:layout','布局管理',202),
        ROW('FINANCE_RECEIPT','design:financeReceipt:required','必填管理',203),
        ROW('FINANCE_RECEIPT','design:financeReceipt:buttons','按钮管理',204),
        ROW('FINANCE_RECEIPT','design:financeReceipt:rows','明细列管理',205),
        ROW('FINANCE_RECEIPT','design:financeReceipt:remove','删除动态字段',206),
        ROW('FINANCE_RECEIPT','design:financeReceipt:publish','发布页面',207),
        ROW('FINANCE_RECEIPT','design:financeReceipt:webhook','调用 Webhook',208),
        ROW('STOCK_ALLOCATE','stock:allocate:transfer','承接销售订单',14),
        ROW('SAMPLE_QUOTE','sample:quote:batchCreate','多款批量报价',9),
        ROW('SAMPLE_QUOTE','sample:quote:transferPrice','回写规格出货价',10),
        ROW('SAMPLE_SCHEDULE','sample:schedule:plan','自动排期',9),
        ROW('SAMPLE_REVIEW','sample:review:dispatch','返修派工',9),
        ROW('SAMPLE_LOAN','sample:loan:scan','逐件扫码借还',11),
        ROW('PRODUCT_ITEM','product:item:gradeApprove','推码审核',27),
        ROW('PRODUCT_ITEM','product:item:gradeRevoke','推码撤审',28),
        ROW('PRODUCT_ITEM','product:item:fillApprove','充绒审核',29),
        ROW('PRODUCT_ITEM','product:item:fillRevoke','充绒撤审',30),
        ROW('PRODUCT_ITEM','product:item:boxApprove','箱规审核',31),
        ROW('PRODUCT_ITEM','product:item:boxRevoke','箱规撤审',32),
        ROW('PRODUCT_ITEM','product:item:boxCopy','跨款带入已审箱规',33)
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
