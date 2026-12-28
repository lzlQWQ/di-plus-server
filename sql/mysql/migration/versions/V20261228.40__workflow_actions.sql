-- V20261228.40 按版本顺序在 .39 后执行，新增 7 个页面、153 个操作点。仅写 menu，保留旧排序及全部原授权。
-- 停写并备份，先执行 checks/销售送货和往来联动_菜单核对.sql。在同一会话严格模式执行，遇错即停并回滚，禁止重放。
START TRANSACTION;
SET @order_root = (SELECT id FROM menu WHERE menu_no='ORDER_ROOT' AND menu_type=1 AND deleted=0 AND disabled_flag=0);
SET @supply_receipt_root = (SELECT id FROM menu WHERE menu_no='SUPPLY_RECEIPT_ROOT' AND menu_type=1 AND deleted=0 AND disabled_flag=0);
SET @supply_settlement_root = (SELECT id FROM menu WHERE menu_no='SUPPLY_SETTLEMENT_ROOT' AND menu_type=1 AND deleted=0 AND disabled_flag=0);
SET @stock_allocate = (SELECT id FROM menu WHERE menu_no='STOCK_ALLOCATE' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @sample_quote = (SELECT id FROM menu WHERE menu_no='SAMPLE_QUOTE' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @sample_schedule = (SELECT id FROM menu WHERE menu_no='SAMPLE_SCHEDULE' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @sample_review = (SELECT id FROM menu WHERE menu_no='SAMPLE_REVIEW' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @sample_loan = (SELECT id FROM menu WHERE menu_no='SAMPLE_LOAN' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @product_item = (SELECT id FROM menu WHERE menu_no='PRODUCT_ITEM' AND menu_type=2 AND deleted=0 AND disabled_flag=0);

-- 校验旧目录、路由、逗号分隔的权限码及待分配主键。历史授权不得因上线新功能而生效。
-- 任一项冲突时不分配主键，首行即因非空约束失败。角色、个人、应用的授权表只读。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id), 0) AS last_id,
               COUNT(CASE WHEN menu_no IN ('SALES_ORDER','SUPPLY_FABRIC_DELIVERY','SUPPLY_ACCESSORY_DELIVERY','FINANCE_PAYABLESTATEMENT','FINANCE_PAYOUT','FINANCE_RECEIVABLESTATEMENT','FINANCE_RECEIPT')
               OR path REGEXP '^/business/(sales/order|supply/(fabric-delivery|accessory-delivery)|finance/(payablestatement|payout|receivablestatement|receipt))(/|$)'
               OR component REGEXP '^/business/(sales/order|supply/(fabric-delivery|accessory-delivery)|finance/(payablestatement|payout|receivablestatement|receipt))(/|$)'
               OR CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
                   '(^|,)[[:space:]]*(',
                   '(sales:order|supply:(fabricdelivery|accessorydelivery)|finance:(payablestatement|payout|receivablestatement|receipt)|',
                   'design:(salesOrder|supply(Fabric|Accessory)Delivery|finance(Payablestatement|Payout|Receivablestatement|Receipt))):|',
                   '(stock:allocate:transfer|sample:(quote:(batchCreate|transferPrice)|schedule:plan|review:dispatch|loan:scan)|',
                   'product:item:(gradeApprove|gradeRevoke|fillApprove|fillRevoke|boxApprove|boxRevoke|boxCopy))[[:space:]]*(,|$))')
               THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0
      AND @order_root IS NOT NULL
      AND @supply_receipt_root IS NOT NULL
      AND @supply_settlement_root IS NOT NULL
      AND @stock_allocate IS NOT NULL
      AND @sample_quote IS NOT NULL
      AND @sample_schedule IS NOT NULL
      AND @sample_review IS NOT NULL
      AND @sample_loan IS NOT NULL
      AND @product_item IS NOT NULL
      AND (SELECT COUNT(*) FROM menu WHERE parent_id BETWEEN m.last_id+1 AND m.last_id+160 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+160)=0
      AND (SELECT COUNT(*) FROM role_menu WHERE deleted=0 AND menu_id BETWEEN m.last_id+1 AND m.last_id+160)=0
      AND (SELECT COUNT(*) FROM role_data_scope WHERE deleted=0 AND data_scope_type IN (760,761,762,764,765,766,767))=0
      AND (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND resource_code REGEXP '^(salesOrder|supply(Fabric|Accessory)Delivery|finance(Payablestatement|Payout|Receivablestatement|Receipt))')=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND (menu_id BETWEEN m.last_id+1 AND m.last_id+160 OR data_scope_type IN (760,761,762,764,765,766,767) OR resource_code REGEXP '^(salesOrder|supply(Fabric|Accessory)Delivery|finance(Payablestatement|Payout|Receivablestatement|Receipt))'))=0
      AND (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP '/(openapi|admin)/(sales/order|supply/(FabricDelivery|AccessoryDelivery)|finance/(payablestatement|payout|receivablestatement|receipt)|pageFields/(salesOrder|supply(Fabric|Accessory)Delivery|finance(Payablestatement|Payout|Receivablestatement|Receipt)))(/|$)')=0
);

-- 销售订单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SALES_ORDER','销售订单',2,@order_root,5,'/business/sales/order/list','/business/sales/order/list.vue','FileTextOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'sales:order:query','sales:order:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@business_page,2,'sales:order:add','sales:order:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'sales:order:update','sales:order:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'sales:order:approve','sales:order:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@business_page,5,'sales:order:unapprove','sales:order:unapprove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','关闭未配余量',3,@business_page,6,'sales:order:close','sales:order:close',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复配货',3,@business_page,7,'sales:order:reopen','sales:order:reopen',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,8,'sales:order:void','sales:order:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转配货',3,@business_page,9,'sales:order:transfer','sales:order:transfer',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@business_page,10,'sales:order:import','sales:order:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,11,'sales:order:export','sales:order:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:salesOrder:edit','design:salesOrder:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:salesOrder:fields','design:salesOrder:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:salesOrder:layout','design:salesOrder:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:salesOrder:required','design:salesOrder:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:salesOrder:buttons','design:salesOrder:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@business_page,205,'design:salesOrder:rows','design:salesOrder:rows',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:salesOrder:remove','design:salesOrder:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:salesOrder:publish','design:salesOrder:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:salesOrder:webhook','design:salesOrder:webhook',@business_page,1,1,1);

-- 面料送货单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SUPPLY_FABRIC_DELIVERY','面料送货单',2,@supply_receipt_root,5,'/business/supply/fabric-delivery/list','/business/supply/fabric-delivery/list.vue','FileTextOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'supply:fabricdelivery:query','supply:fabricdelivery:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@business_page,2,'supply:fabricdelivery:add','supply:fabricdelivery:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'supply:fabricdelivery:update','supply:fabricdelivery:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'supply:fabricdelivery:approve','supply:fabricdelivery:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@business_page,5,'supply:fabricdelivery:reverse','supply:fabricdelivery:reverse',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,6,'supply:fabricdelivery:void','supply:fabricdelivery:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转采购收货',3,@business_page,7,'supply:fabricdelivery:transfer','supply:fabricdelivery:transfer',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@business_page,8,'supply:fabricdelivery:import','supply:fabricdelivery:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,9,'supply:fabricdelivery:export','supply:fabricdelivery:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:supplyFabricDelivery:edit','design:supplyFabricDelivery:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:supplyFabricDelivery:fields','design:supplyFabricDelivery:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:supplyFabricDelivery:layout','design:supplyFabricDelivery:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:supplyFabricDelivery:required','design:supplyFabricDelivery:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:supplyFabricDelivery:buttons','design:supplyFabricDelivery:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:supplyFabricDelivery:remove','design:supplyFabricDelivery:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:supplyFabricDelivery:publish','design:supplyFabricDelivery:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:supplyFabricDelivery:webhook','design:supplyFabricDelivery:webhook',@business_page,1,1,1);

-- 辅料送货单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SUPPLY_ACCESSORY_DELIVERY','辅料送货单',2,@supply_receipt_root,6,'/business/supply/accessory-delivery/list','/business/supply/accessory-delivery/list.vue','FileTextOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'supply:accessorydelivery:query','supply:accessorydelivery:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@business_page,2,'supply:accessorydelivery:add','supply:accessorydelivery:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'supply:accessorydelivery:update','supply:accessorydelivery:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'supply:accessorydelivery:approve','supply:accessorydelivery:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@business_page,5,'supply:accessorydelivery:reverse','supply:accessorydelivery:reverse',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,6,'supply:accessorydelivery:void','supply:accessorydelivery:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转采购收货',3,@business_page,7,'supply:accessorydelivery:transfer','supply:accessorydelivery:transfer',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@business_page,8,'supply:accessorydelivery:import','supply:accessorydelivery:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,9,'supply:accessorydelivery:export','supply:accessorydelivery:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:supplyAccessoryDelivery:edit','design:supplyAccessoryDelivery:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:supplyAccessoryDelivery:fields','design:supplyAccessoryDelivery:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:supplyAccessoryDelivery:layout','design:supplyAccessoryDelivery:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:supplyAccessoryDelivery:required','design:supplyAccessoryDelivery:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:supplyAccessoryDelivery:buttons','design:supplyAccessoryDelivery:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:supplyAccessoryDelivery:remove','design:supplyAccessoryDelivery:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:supplyAccessoryDelivery:publish','design:supplyAccessoryDelivery:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:supplyAccessoryDelivery:webhook','design:supplyAccessoryDelivery:webhook',@business_page,1,1,1);

-- 应付对账单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_PAYABLESTATEMENT','应付对账单',2,@supply_settlement_root,61,'/business/finance/payablestatement/list','/business/finance/payablestatement/list.vue','FileTextOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'finance:payablestatement:query','finance:payablestatement:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@business_page,2,'finance:payablestatement:add','finance:payablestatement:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'finance:payablestatement:update','finance:payablestatement:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'finance:payablestatement:approve','finance:payablestatement:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@business_page,5,'finance:payablestatement:unapprove','finance:payablestatement:unapprove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@business_page,6,'finance:payablestatement:post','finance:payablestatement:post',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@business_page,7,'finance:payablestatement:reverse','finance:payablestatement:reverse',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,8,'finance:payablestatement:void','finance:payablestatement:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@business_page,9,'finance:payablestatement:import','finance:payablestatement:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,10,'finance:payablestatement:export','finance:payablestatement:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','选择来源',3,@business_page,11,'finance:payablestatement:source','finance:payablestatement:source',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结算',3,@business_page,12,'finance:payablestatement:settle','finance:payablestatement:settle',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销结算',3,@business_page,13,'finance:payablestatement:unsettle','finance:payablestatement:unsettle',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询核销',3,@business_page,14,'finance:payablestatement:matchQuery','finance:payablestatement:matchQuery',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:financePayablestatement:edit','design:financePayablestatement:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:financePayablestatement:fields','design:financePayablestatement:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:financePayablestatement:layout','design:financePayablestatement:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:financePayablestatement:required','design:financePayablestatement:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:financePayablestatement:buttons','design:financePayablestatement:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@business_page,205,'design:financePayablestatement:rows','design:financePayablestatement:rows',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:financePayablestatement:remove','design:financePayablestatement:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:financePayablestatement:publish','design:financePayablestatement:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:financePayablestatement:webhook','design:financePayablestatement:webhook',@business_page,1,1,1);

-- 付款单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_PAYOUT','付款单',2,@supply_settlement_root,62,'/business/finance/payout/list','/business/finance/payout/list.vue','FileTextOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'finance:payout:query','finance:payout:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@business_page,2,'finance:payout:add','finance:payout:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'finance:payout:update','finance:payout:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'finance:payout:approve','finance:payout:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@business_page,5,'finance:payout:unapprove','finance:payout:unapprove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@business_page,6,'finance:payout:post','finance:payout:post',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@business_page,7,'finance:payout:reverse','finance:payout:reverse',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,8,'finance:payout:void','finance:payout:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@business_page,9,'finance:payout:import','finance:payout:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,10,'finance:payout:export','finance:payout:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','选择来源',3,@business_page,11,'finance:payout:source','finance:payout:source',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:financePayout:edit','design:financePayout:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:financePayout:fields','design:financePayout:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:financePayout:layout','design:financePayout:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:financePayout:required','design:financePayout:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:financePayout:buttons','design:financePayout:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@business_page,205,'design:financePayout:rows','design:financePayout:rows',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:financePayout:remove','design:financePayout:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:financePayout:publish','design:financePayout:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:financePayout:webhook','design:financePayout:webhook',@business_page,1,1,1);

-- 应收对账单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_RECEIVABLESTATEMENT','应收对账单',2,@supply_settlement_root,91,'/business/finance/receivablestatement/list','/business/finance/receivablestatement/list.vue','FileTextOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'finance:receivablestatement:query','finance:receivablestatement:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@business_page,2,'finance:receivablestatement:add','finance:receivablestatement:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'finance:receivablestatement:update','finance:receivablestatement:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'finance:receivablestatement:approve','finance:receivablestatement:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@business_page,5,'finance:receivablestatement:unapprove','finance:receivablestatement:unapprove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@business_page,6,'finance:receivablestatement:post','finance:receivablestatement:post',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@business_page,7,'finance:receivablestatement:reverse','finance:receivablestatement:reverse',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,8,'finance:receivablestatement:void','finance:receivablestatement:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@business_page,9,'finance:receivablestatement:import','finance:receivablestatement:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,10,'finance:receivablestatement:export','finance:receivablestatement:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','选择来源',3,@business_page,11,'finance:receivablestatement:source','finance:receivablestatement:source',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结算',3,@business_page,12,'finance:receivablestatement:settle','finance:receivablestatement:settle',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销结算',3,@business_page,13,'finance:receivablestatement:unsettle','finance:receivablestatement:unsettle',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询核销',3,@business_page,14,'finance:receivablestatement:matchQuery','finance:receivablestatement:matchQuery',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:financeReceivablestatement:edit','design:financeReceivablestatement:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:financeReceivablestatement:fields','design:financeReceivablestatement:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:financeReceivablestatement:layout','design:financeReceivablestatement:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:financeReceivablestatement:required','design:financeReceivablestatement:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:financeReceivablestatement:buttons','design:financeReceivablestatement:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@business_page,205,'design:financeReceivablestatement:rows','design:financeReceivablestatement:rows',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:financeReceivablestatement:remove','design:financeReceivablestatement:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:financeReceivablestatement:publish','design:financeReceivablestatement:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:financeReceivablestatement:webhook','design:financeReceivablestatement:webhook',@business_page,1,1,1);

-- 收款单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_RECEIPT','收款单',2,@supply_settlement_root,92,'/business/finance/receipt/list','/business/finance/receipt/list.vue','FileTextOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'finance:receipt:query','finance:receipt:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新建',3,@business_page,2,'finance:receipt:add','finance:receipt:add',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑',3,@business_page,3,'finance:receipt:update','finance:receipt:update',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@business_page,4,'finance:receipt:approve','finance:receipt:approve',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@business_page,5,'finance:receipt:unapprove','finance:receipt:unapprove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','过账',3,@business_page,6,'finance:receipt:post','finance:receipt:post',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','冲销',3,@business_page,7,'finance:receipt:reverse','finance:receipt:reverse',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@business_page,8,'finance:receipt:void','finance:receipt:void',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@business_page,9,'finance:receipt:import','finance:receipt:import',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,10,'finance:receipt:export','finance:receipt:export',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','选择来源',3,@business_page,11,'finance:receipt:source','finance:receipt:source',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@business_page,200,'design:financeReceipt:edit','design:financeReceipt:edit',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@business_page,201,'design:financeReceipt:fields','design:financeReceipt:fields',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@business_page,202,'design:financeReceipt:layout','design:financeReceipt:layout',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@business_page,203,'design:financeReceipt:required','design:financeReceipt:required',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@business_page,204,'design:financeReceipt:buttons','design:financeReceipt:buttons',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@business_page,205,'design:financeReceipt:rows','design:financeReceipt:rows',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@business_page,206,'design:financeReceipt:remove','design:financeReceipt:remove',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@business_page,207,'design:financeReceipt:publish','design:financeReceipt:publish',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@business_page,208,'design:financeReceipt:webhook','design:financeReceipt:webhook',@business_page,1,1,1);

-- 既有业务单据和款号页面的独立操作
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','承接销售订单',3,@stock_allocate,14,'stock:allocate:transfer','stock:allocate:transfer',@stock_allocate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','多款批量报价',3,@sample_quote,9,'sample:quote:batchCreate','sample:quote:batchCreate',@sample_quote,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','回写规格出货价',3,@sample_quote,10,'sample:quote:transferPrice','sample:quote:transferPrice',@sample_quote,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','自动排期',3,@sample_schedule,9,'sample:schedule:plan','sample:schedule:plan',@sample_schedule,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','返修派工',3,@sample_review,9,'sample:review:dispatch','sample:review:dispatch',@sample_review,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','逐件扫码借还',3,@sample_loan,11,'sample:loan:scan','sample:loan:scan',@sample_loan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','推码审核',3,@product_item,27,'product:item:gradeApprove','product:item:gradeApprove',@product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','推码撤审',3,@product_item,28,'product:item:gradeRevoke','product:item:gradeRevoke',@product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','充绒审核',3,@product_item,29,'product:item:fillApprove','product:item:fillApprove',@product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','充绒撤审',3,@product_item,30,'product:item:fillRevoke','product:item:fillRevoke',@product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','箱规审核',3,@product_item,31,'product:item:boxApprove','product:item:boxApprove',@product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','箱规撤审',3,@product_item,32,'product:item:boxRevoke','product:item:boxRevoke',@product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','跨款带入已审箱规',3,@product_item,33,'product:item:boxCopy','product:item:boxCopy',@product_item,1,1,1);
COMMIT;
