-- 业务页面共用布局及动态字段维护权限。保留原发布内容，不授权既有角色。
START TRANSACTION;
SET @layout_id=(SELECT COALESCE(MAX(id),0) FROM support_page_design);
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productCategory','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productCategory');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productStyle','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productStyle');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productBrand','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productBrand');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productColor','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productColor');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productColorCategory','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productColorCategory');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productSizeGroup','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productSizeGroup');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productSize','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productSize');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productItem','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productItem');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'materialCategory','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='materialCategory');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'materialConversion','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='materialConversion');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'materialItem','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='materialItem');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'materialAccessory','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='materialAccessory');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'partnerFactoryCategory','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='partnerFactoryCategory');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'partnerSupplierCategory','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='partnerSupplierCategory');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'partnerFactory','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='partnerFactory');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'partnerSupplier','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='partnerSupplier');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'basicCurrency','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='basicCurrency');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'basicCountry','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='basicCountry');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'basicCompany','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='basicCompany');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'basicTransport','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='basicTransport');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'basicDeliveryAddress','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='basicDeliveryAddress');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'basicDeliveryCategory','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='basicDeliveryCategory');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'basicDeliveryCompany','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='basicDeliveryCompany');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'partnerSupplierAddress','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='partnerSupplierAddress');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'customer','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='customer');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'basicCovenant','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='basicCovenant');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'basicBankAccount','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='basicBankAccount');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productStandard','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productStandard');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'fabricPurchase','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='fabricPurchase');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'accessoryPurchase','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='accessoryPurchase');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productionOrder','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productionOrder');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'fabricRequisition','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='fabricRequisition');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'accessoryRequisition','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='accessoryRequisition');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'processGroup','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='processGroup');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'processOperation','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='processOperation');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'processCategory','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='processCategory');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'processOutsource','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='processOutsource');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'processPart','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='processPart');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplySubject','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplySubject');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyReceipt','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyReceipt');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyQuality','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyQuality');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyInbound','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyInbound');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyReject','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyReject');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyReturn','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyReturn');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyHold','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyHold');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyTransit','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyTransit');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyIssue','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyIssue');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyExtra','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyExtra');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyRefund','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyRefund');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyBom','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyBom');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplySubstitute','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplySubstitute');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyRate','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyRate');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplySchedule','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplySchedule');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyProgress','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyProgress');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyOutsource','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyOutsource');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyAccept','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyAccept');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplySettlement','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplySettlement');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'supplyPayment','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='supplyPayment');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'basicWarehouse','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='basicWarehouse');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'basicLocation','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='basicLocation');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productSuitPart','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productSuitPart');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productSizePart','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productSizePart');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productSizePartCategory','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productSizePartCategory');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productCraft','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productCraft');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productCraftCategory','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productCraftCategory');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'productItemRoute','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='productItemRoute');
SET @layout_id=@layout_id+1;
INSERT INTO support_page_design(id,resource_code,layout_text) SELECT @layout_id,'materialControl','{"fields":[],"actions":[]}' WHERE NOT EXISTS (SELECT 1 FROM support_page_design WHERE resource_code='materialControl');
SET @menu_id=(SELECT COALESCE(MAX(id),0) FROM menu);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','款号分类扩展导出',3,m.id,97,'product:category:export','product:category:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/category/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:category:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','款式风格扩展导入',3,m.id,97,'product:style:import','product:style:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/style/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:style:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','款式风格扩展导出',3,m.id,97,'product:style:export','product:style:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/style/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:style:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','品牌档案扩展导出',3,m.id,97,'product:brand:export','product:brand:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/brand/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:brand:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','颜色分类扩展导出',3,m.id,97,'product:color:export','product:color:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/color/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:color:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','尺码档案扩展导出',3,m.id,97,'product:sizeGroup:export','product:sizeGroup:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/size-group/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:sizeGroup:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','物料分类扩展导出',3,m.id,97,'material:category:export','material:category:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/material/category/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='material:category:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','单位换算扩展导入',3,m.id,97,'material:conversion:import','material:conversion:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/material/conversion/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='material:conversion:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','单位换算扩展导出',3,m.id,97,'material:conversion:export','material:conversion:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/material/conversion/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='material:conversion:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','加工厂分类扩展导入',3,m.id,97,'partner:factoryCategory:import','partner:factoryCategory:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/partner/factory-category/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='partner:factoryCategory:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','加工厂分类扩展导出',3,m.id,97,'partner:factoryCategory:export','partner:factoryCategory:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/partner/factory-category/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='partner:factoryCategory:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','供应商分类扩展导入',3,m.id,97,'partner:supplierCategory:import','partner:supplierCategory:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/partner/supplier-category/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='partner:supplierCategory:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','供应商分类扩展导出',3,m.id,97,'partner:supplierCategory:export','partner:supplierCategory:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/partner/supplier-category/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='partner:supplierCategory:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','币种档案扩展导入',3,m.id,97,'basic:currency:import','basic:currency:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/basic/currency/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='basic:currency:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','国家地区档案扩展导入',3,m.id,97,'basic:country:import','basic:country:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/basic/country/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='basic:country:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','订单物料计划扩展导出',3,m.id,97,'order:materialplan:export','order:materialplan:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/order/material-plan/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='order:materialplan:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','工序组档案扩展导入',3,m.id,97,'process:group:import','process:group:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/process/group/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='process:group:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','工序分类扩展导入',3,m.id,97,'process:category:import','process:category:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/process/operation/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='process:category:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','工序分类扩展导出',3,m.id,97,'process:category:export','process:category:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/process/operation/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='process:category:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','外发工序扩展导入',3,m.id,97,'process:outsource:import','process:outsource:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/process/outsource/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='process:outsource:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','凭证科目扩展导入',3,m.id,97,'supply:subject:import','supply:subject:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/subject/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:subject:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','凭证科目扩展导出',3,m.id,97,'supply:subject:export','supply:subject:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/subject/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:subject:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','采购收货扩展导入',3,m.id,97,'supply:receipt:import','supply:receipt:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/receipt/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:receipt:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','采购收货扩展导出',3,m.id,97,'supply:receipt:export','supply:receipt:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/receipt/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:receipt:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','来料质检扩展导入',3,m.id,97,'supply:quality:import','supply:quality:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/quality/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:quality:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','来料质检扩展导出',3,m.id,97,'supply:quality:export','supply:quality:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/quality/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:quality:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','采购入库扩展导入',3,m.id,97,'supply:inbound:import','supply:inbound:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/inbound/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:inbound:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','采购入库扩展导出',3,m.id,97,'supply:inbound:export','supply:inbound:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/inbound/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:inbound:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','不良退货扩展导入',3,m.id,97,'supply:reject:import','supply:reject:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/reject/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:reject:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','不良退货扩展导出',3,m.id,97,'supply:reject:export','supply:reject:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/reject/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:reject:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','采购退货扩展导入',3,m.id,97,'supply:return:import','supply:return:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/return/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:return:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','采购退货扩展导出',3,m.id,97,'supply:return:export','supply:return:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/return/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:return:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','库存抵扣扩展导入',3,m.id,97,'supply:hold:import','supply:hold:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/hold/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:hold:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','库存抵扣扩展导出',3,m.id,97,'supply:hold:export','supply:hold:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/hold/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:hold:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','在途抵扣扩展导入',3,m.id,97,'supply:transit:import','supply:transit:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/transit/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:transit:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','在途抵扣扩展导出',3,m.id,97,'supply:transit:export','supply:transit:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/transit/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:transit:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','生产领料扩展导入',3,m.id,97,'supply:issue:import','supply:issue:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/issue/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:issue:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','生产领料扩展导出',3,m.id,97,'supply:issue:export','supply:issue:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/issue/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:issue:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','生产补料扩展导入',3,m.id,97,'supply:extra:import','supply:extra:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/extra/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:extra:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','生产补料扩展导出',3,m.id,97,'supply:extra:export','supply:extra:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/extra/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:extra:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','生产退料扩展导入',3,m.id,97,'supply:refund:import','supply:refund:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/refund/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:refund:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','生产退料扩展导出',3,m.id,97,'supply:refund:export','supply:refund:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/refund/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:refund:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','BOM 版本扩展导入',3,m.id,97,'supply:bom:import','supply:bom:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/bom/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:bom:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','BOM 版本扩展导出',3,m.id,97,'supply:bom:export','supply:bom:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/bom/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:bom:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','替代料审批扩展导入',3,m.id,97,'supply:substitute:import','supply:substitute:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/substitute/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:substitute:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','替代料审批扩展导出',3,m.id,97,'supply:substitute:export','supply:substitute:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/substitute/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:substitute:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','工价审批扩展导入',3,m.id,97,'supply:rate:import','supply:rate:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/rate/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:rate:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','工价审批扩展导出',3,m.id,97,'supply:rate:export','supply:rate:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/rate/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:rate:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','生产排产扩展导入',3,m.id,97,'supply:schedule:import','supply:schedule:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/schedule/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:schedule:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','生产排产扩展导出',3,m.id,97,'supply:schedule:export','supply:schedule:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/schedule/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:schedule:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','生产报工扩展导入',3,m.id,97,'supply:progress:import','supply:progress:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/progress/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:progress:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','生产报工扩展导出',3,m.id,97,'supply:progress:export','supply:progress:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/progress/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:progress:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','外发加工扩展导入',3,m.id,97,'supply:outsource:import','supply:outsource:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/outsource/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:outsource:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','外发加工扩展导出',3,m.id,97,'supply:outsource:export','supply:outsource:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/outsource/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:outsource:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','外发验收扩展导入',3,m.id,97,'supply:accept:import','supply:accept:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/accept/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:accept:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','外发验收扩展导出',3,m.id,97,'supply:accept:export','supply:accept:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/accept/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:accept:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','应付结算扩展导入',3,m.id,97,'supply:settlement:import','supply:settlement:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/settlement/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:settlement:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','应付结算扩展导出',3,m.id,97,'supply:settlement:export','supply:settlement:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/settlement/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:settlement:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','付款登记扩展导入',3,m.id,97,'supply:payment:import','supply:payment:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/payment/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:payment:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','付款登记扩展导出',3,m.id,97,'supply:payment:export','supply:payment:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/payment/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:payment:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','库存台账扩展导出',3,m.id,97,'supply:inventory:export','supply:inventory:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/supply/inventory/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='supply:inventory:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','套装部位档案扩展导入',3,m.id,97,'product:suitPart:import','product:suitPart:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/suit-part/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:suitPart:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','尺寸部位分类扩展导入',3,m.id,97,'product:sizePartCategory:import','product:sizePartCategory:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/size-part/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:sizePartCategory:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','尺寸部位分类扩展导出',3,m.id,97,'product:sizePartCategory:export','product:sizePartCategory:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/size-part/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:sizePartCategory:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','工艺说明扩展导入',3,m.id,97,'product:craft:import','product:craft:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/craft/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:craft:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','工艺说明分类扩展导入',3,m.id,97,'product:craftCategory:import','product:craftCategory:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/craft/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:craftCategory:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','工艺说明分类扩展导出',3,m.id,97,'product:craftCategory:export','product:craftCategory:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/craft/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:craftCategory:export' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','款工艺路线扩展导入',3,m.id,97,'product:route:import','product:route:import',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/item-route/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:route:import' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','款工艺路线扩展导出',3,m.id,97,'product:route:export','product:route:export',m.id,1,1,1 FROM menu m
WHERE m.path='/business/product/item-route/list' AND m.deleted=0 AND NOT EXISTS (SELECT 1 FROM menu WHERE api_perms='product:route:export' AND deleted=0);
COMMIT;
