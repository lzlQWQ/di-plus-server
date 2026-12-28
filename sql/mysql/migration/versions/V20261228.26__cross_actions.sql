-- V20261228.26 跨模块联动，仅为 18 个原页面新增 41 个独立操作。保留全部既有授权，不授予任何角色或个人。
-- 停写并完成备份，执行 checks/跨模块操作_升级核对.sql。按版本依次在同一连接执行，出错即停并回滚，禁止重放。
START TRANSACTION;
SET @product_item = (SELECT id FROM menu WHERE menu_no='PRODUCT_ITEM' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @material_item = (SELECT id FROM menu WHERE menu_no='MATERIAL_ITEM' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @material_accessory = (SELECT id FROM menu WHERE menu_no='MATERIAL_ACCESSORY' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @product_barcode = (SELECT id FROM menu WHERE menu_no='PRODUCT_BARCODE' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @product_price = (SELECT id FROM menu WHERE menu_no='PRODUCT_PRICE' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @supply_fabric_quality = (SELECT id FROM menu WHERE menu_no='SUPPLY_FABRIC_QUALITY' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @supply_accessory_quality = (SELECT id FROM menu WHERE menu_no='SUPPLY_ACCESSORY_QUALITY' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @stock_allocate = (SELECT id FROM menu WHERE menu_no='STOCK_ALLOCATE' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @production_order = (SELECT id FROM menu WHERE menu_no='PRODUCTION_ORDER' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @sample_loan = (SELECT id FROM menu WHERE menu_no='SAMPLE_LOAN' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @sample_wage = (SELECT id FROM menu WHERE menu_no='SAMPLE_WAGE' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @finance_payableopening = (SELECT id FROM menu WHERE menu_no='FINANCE_PAYABLEOPENING' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @finance_payableadjust = (SELECT id FROM menu WHERE menu_no='FINANCE_PAYABLEADJUST' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @finance_payableexpense = (SELECT id FROM menu WHERE menu_no='FINANCE_PAYABLEEXPENSE' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @finance_receivableopening = (SELECT id FROM menu WHERE menu_no='FINANCE_RECEIVABLEOPENING' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @finance_advance = (SELECT id FROM menu WHERE menu_no='FINANCE_ADVANCE' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @finance_receivableadjust = (SELECT id FROM menu WHERE menu_no='FINANCE_RECEIVABLEADJUST' AND menu_type=2 AND deleted=0 AND disabled_flag=0);
SET @customer_archive = (SELECT id FROM menu WHERE menu_no='CUSTOMER_ARCHIVE' AND menu_type=2 AND deleted=0 AND disabled_flag=0);

-- menu 只按主键唯一。前端权限、后端逗号分隔的权限、即将使用的菜单编号均须无冲突。
-- 页面缺失、权限已存在或遗留授权命中时，不分配主键，首次插入即失败。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id), 0) AS last_id,
               COUNT(CASE WHEN CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
                   '(^|,)[[:space:]]*(',
                   'product:item:(usage|techQuery|techSave)|',
                   'material:item:usage|',
                   'material:accessory:usage|',
                   'product:barcode:(approve|revoke)|',
                   'product:customerPrice:(query|add|update|approve|revoke|export|quote)|',
                   'supply:fabricquality:(batch|exempt)|',
                   'supply:accessoryquality:(batch|exempt)|',
                   'stock:allocate:(close|reopen)|',
                   'order:productionorder:transfer|',
                   'sample:loan:(partialReturn|returnHistory)|',
                   'sample:wage:transfer|',
                   'finance:payableopening:matchQuery|',
                   'finance:payableadjust:matchQuery|',
                   'finance:payableexpense:(matchQuery|matchAdd|matchUpdate|matchConfirm|matchWithdraw|matchVoid)|',
                   'finance:receivableopening:matchQuery|',
                   'finance:advance:(matchQuery|matchAdd|matchUpdate|matchConfirm|matchWithdraw|matchVoid)|',
                   'finance:receivableadjust:matchQuery|',
                   'design:customer:rows',
                   ')[[:space:]]*(,|$)') THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0
      AND @product_item IS NOT NULL
      AND @material_item IS NOT NULL
      AND @material_accessory IS NOT NULL
      AND @product_barcode IS NOT NULL
      AND @product_price IS NOT NULL
      AND @supply_fabric_quality IS NOT NULL
      AND @supply_accessory_quality IS NOT NULL
      AND @stock_allocate IS NOT NULL
      AND @production_order IS NOT NULL
      AND @sample_loan IS NOT NULL
      AND @sample_wage IS NOT NULL
      AND @finance_payableopening IS NOT NULL
      AND @finance_payableadjust IS NOT NULL
      AND @finance_payableexpense IS NOT NULL
      AND @finance_receivableopening IS NOT NULL
      AND @finance_advance IS NOT NULL
      AND @finance_receivableadjust IS NOT NULL
      AND @customer_archive IS NOT NULL
      AND (SELECT COUNT(*) FROM role_menu WHERE deleted=0 AND menu_id BETWEEN m.last_id+1 AND m.last_id+41)=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND menu_id BETWEEN m.last_id+1 AND m.last_id+41)=0
);

-- 款号档案
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看使用记录',3,@product_item,20,'product:item:usage','product:item:usage',@product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','款号技术明细查询',3,@product_item,21,'product:item:techQuery','product:item:techQuery',@product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','款号技术明细维护',3,@product_item,22,'product:item:techSave','product:item:techSave',@product_item,1,1,1);

-- 面料档案
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看使用记录',3,@material_item,20,'material:item:usage','material:item:usage',@material_item,1,1,1);

-- 辅料档案
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看使用记录',3,@material_accessory,20,'material:accessory:usage','material:accessory:usage',@material_accessory,1,1,1);

-- 条码管理
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核条码',3,@product_barcode,6,'product:barcode:approve','product:barcode:approve',@product_barcode,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核条码',3,@product_barcode,7,'product:barcode:revoke','product:barcode:revoke',@product_barcode,1,1,1);

-- 价格管理
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看客户授权价与等级价',3,@product_price,7,'product:customerPrice:query','product:customerPrice:query',@product_price,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增客户价',3,@product_price,8,'product:customerPrice:add','product:customerPrice:add',@product_price,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改客户价',3,@product_price,9,'product:customerPrice:update','product:customerPrice:update',@product_price,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核客户价',3,@product_price,10,'product:customerPrice:approve','product:customerPrice:approve',@product_price,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审客户价',3,@product_price,11,'product:customerPrice:revoke','product:customerPrice:revoke',@product_price,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出客户价',3,@product_price,12,'product:customerPrice:export','product:customerPrice:export',@product_price,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按客户选用已审价',3,@product_price,13,'product:customerPrice:quote','product:customerPrice:quote',@product_price,1,1,1);

-- 面料检验单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量检验',3,@supply_fabric_quality,10,'supply:fabricquality:batch','supply:fabricquality:batch',@supply_fabric_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','免检放行',3,@supply_fabric_quality,11,'supply:fabricquality:exempt','supply:fabricquality:exempt',@supply_fabric_quality,1,1,1);

-- 辅料检验单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','批量检验',3,@supply_accessory_quality,10,'supply:accessoryquality:batch','supply:accessoryquality:batch',@supply_accessory_quality,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','免检放行',3,@supply_accessory_quality,11,'supply:accessoryquality:exempt','supply:accessoryquality:exempt',@supply_accessory_quality,1,1,1);

-- 配货单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','关闭未发余量',3,@stock_allocate,12,'stock:allocate:close','stock:allocate:close',@stock_allocate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复配货',3,@stock_allocate,13,'stock:allocate:reopen','stock:allocate:reopen',@stock_allocate,1,1,1);

-- 生产订单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','生产订单转单',3,@production_order,19,'order:productionorder:transfer','order:productionorder:transfer',@production_order,1,1,1);

-- 样衣借还
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','分次归还',3,@sample_loan,9,'sample:loan:partialReturn','sample:loan:partialReturn',@sample_loan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','归还记录',3,@sample_loan,10,'sample:loan:returnHistory','sample:loan:returnHistory',@sample_loan,1,1,1);

-- 样衣工工资
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','从进度或产能带入工资',3,@sample_wage,9,'sample:wage:transfer','sample:wage:transfer',@sample_wage,1,1,1);

-- 应付款期初
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询核销',3,@finance_payableopening,11,'finance:payableopening:matchQuery','finance:payableopening:matchQuery',@finance_payableopening,1,1,1);

-- 应付调账单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询核销',3,@finance_payableadjust,11,'finance:payableadjust:matchQuery','finance:payableadjust:matchQuery',@finance_payableadjust,1,1,1);

-- 应付异常费用单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询核销',3,@finance_payableexpense,11,'finance:payableexpense:matchQuery','finance:payableexpense:matchQuery',@finance_payableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增核销',3,@finance_payableexpense,12,'finance:payableexpense:matchAdd','finance:payableexpense:matchAdd',@finance_payableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改核销',3,@finance_payableexpense,13,'finance:payableexpense:matchUpdate','finance:payableexpense:matchUpdate',@finance_payableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认核销',3,@finance_payableexpense,14,'finance:payableexpense:matchConfirm','finance:payableexpense:matchConfirm',@finance_payableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回核销',3,@finance_payableexpense,15,'finance:payableexpense:matchWithdraw','finance:payableexpense:matchWithdraw',@finance_payableexpense,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废核销',3,@finance_payableexpense,16,'finance:payableexpense:matchVoid','finance:payableexpense:matchVoid',@finance_payableexpense,1,1,1);

-- 应收款期初
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询核销',3,@finance_receivableopening,11,'finance:receivableopening:matchQuery','finance:receivableopening:matchQuery',@finance_receivableopening,1,1,1);

-- 预收款单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询核销',3,@finance_advance,11,'finance:advance:matchQuery','finance:advance:matchQuery',@finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增核销',3,@finance_advance,12,'finance:advance:matchAdd','finance:advance:matchAdd',@finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改核销',3,@finance_advance,13,'finance:advance:matchUpdate','finance:advance:matchUpdate',@finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认核销',3,@finance_advance,14,'finance:advance:matchConfirm','finance:advance:matchConfirm',@finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤回核销',3,@finance_advance,15,'finance:advance:matchWithdraw','finance:advance:matchWithdraw',@finance_advance,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废核销',3,@finance_advance,16,'finance:advance:matchVoid','finance:advance:matchVoid',@finance_advance,1,1,1);

-- 应收调账单
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询核销',3,@finance_receivableadjust,11,'finance:receivableadjust:matchQuery','finance:receivableadjust:matchQuery',@finance_receivableadjust,1,1,1);

-- 客户档案
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@customer_archive,445,'design:customer:rows','design:customer:rows',@customer_archive,1,1,1);
COMMIT;
