-- 仅安装菜单与权限定义，不自动给现有角色授权。两个父目录均须存在且唯一。
START TRANSACTION;
SET @basic = (SELECT id FROM menu WHERE menu_no='BASIC_ROOT' AND deleted=0);
SET @partner = (SELECT id FROM menu WHERE menu_no='PARTNER_ROOT' AND deleted=0);
SET @start = (SELECT MAX(id) FROM menu);
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,api_perms,web_perms,icon,context_menu_id,perms_type,create_by,update_by)
SELECT @start+n,num,title,kind,parent,seq,route,page,perm,perm,glyph,IF(kind=3,parent,NULL),1,1,1
FROM (VALUES
    ROW(10,'BASIC_TRANSPORT','运输方式档案',2,@basic,4,'/business/basic/transport/list','/business/basic/transport/list.vue',NULL,'CarOutlined'),
    ROW(11,'','查询',3,@start+10,1,NULL,NULL,'basic:transport:query',NULL),
    ROW(12,'','新建',3,@start+10,2,NULL,NULL,'basic:transport:add',NULL),
    ROW(13,'','修改',3,@start+10,3,NULL,NULL,'basic:transport:update',NULL),
    ROW(14,'','删除',3,@start+10,4,NULL,NULL,'basic:transport:delete',NULL),
    ROW(15,'','启停',3,@start+10,5,NULL,NULL,'basic:transport:disabled',NULL),
    ROW(16,'','导入',3,@start+10,6,NULL,NULL,'basic:transport:import',NULL),
    ROW(17,'','导出',3,@start+10,7,NULL,NULL,'basic:transport:export',NULL),
    ROW(20,'BASIC_DELIVERY_ADDRESS','送货地址档案',2,@basic,5,'/business/basic/delivery-address/list','/business/basic/delivery-address/list.vue',NULL,'EnvironmentOutlined'),
    ROW(21,'','查询',3,@start+20,1,NULL,NULL,'basic:deliveryaddress:query',NULL),
    ROW(22,'','新建',3,@start+20,2,NULL,NULL,'basic:deliveryaddress:add',NULL),
    ROW(23,'','修改',3,@start+20,3,NULL,NULL,'basic:deliveryaddress:update',NULL),
    ROW(24,'','删除',3,@start+20,4,NULL,NULL,'basic:deliveryaddress:delete',NULL),
    ROW(25,'','启停',3,@start+20,5,NULL,NULL,'basic:deliveryaddress:disabled',NULL),
    ROW(26,'','导入',3,@start+20,6,NULL,NULL,'basic:deliveryaddress:import',NULL),
    ROW(27,'','导出',3,@start+20,7,NULL,NULL,'basic:deliveryaddress:export',NULL),
    ROW(30,'BASIC_DELIVERY_CATEGORY','送货公司分类',2,@basic,6,'/business/basic/delivery-category/list','/business/basic/delivery-category/list.vue',NULL,'ApartmentOutlined'),
    ROW(31,'','查询',3,@start+30,1,NULL,NULL,'basic:deliverycategory:query',NULL),
    ROW(32,'','新建',3,@start+30,2,NULL,NULL,'basic:deliverycategory:add',NULL),
    ROW(33,'','修改',3,@start+30,3,NULL,NULL,'basic:deliverycategory:update',NULL),
    ROW(34,'','删除',3,@start+30,4,NULL,NULL,'basic:deliverycategory:delete',NULL),
    ROW(35,'','启停',3,@start+30,5,NULL,NULL,'basic:deliverycategory:disabled',NULL),
    ROW(36,'','导入',3,@start+30,6,NULL,NULL,'basic:deliverycategory:import',NULL),
    ROW(37,'','导出',3,@start+30,7,NULL,NULL,'basic:deliverycategory:export',NULL),
    ROW(40,'BASIC_DELIVERY_COMPANY','送货公司档案',2,@basic,7,'/business/basic/delivery-company/list','/business/basic/delivery-company/list.vue',NULL,'ShopOutlined'),
    ROW(41,'','查询',3,@start+40,1,NULL,NULL,'basic:deliverycompany:query',NULL),
    ROW(42,'','新建',3,@start+40,2,NULL,NULL,'basic:deliverycompany:add',NULL),
    ROW(43,'','修改',3,@start+40,3,NULL,NULL,'basic:deliverycompany:update',NULL),
    ROW(44,'','删除',3,@start+40,4,NULL,NULL,'basic:deliverycompany:delete',NULL),
    ROW(45,'','启停',3,@start+40,5,NULL,NULL,'basic:deliverycompany:disabled',NULL),
    ROW(46,'','导入',3,@start+40,6,NULL,NULL,'basic:deliverycompany:import',NULL),
    ROW(47,'','导出',3,@start+40,7,NULL,NULL,'basic:deliverycompany:export',NULL),
    ROW(50,'PARTNER_SUPPLIER_ADDRESS','供应商地址档案',2,@partner,5,'/business/partner/supplier-address/list','/business/partner/supplier-address/list.vue',NULL,'ContactsOutlined'),
    ROW(51,'','查询',3,@start+50,1,NULL,NULL,'partner:supplieraddress:query',NULL),
    ROW(52,'','新建',3,@start+50,2,NULL,NULL,'partner:supplieraddress:add',NULL),
    ROW(53,'','修改',3,@start+50,3,NULL,NULL,'partner:supplieraddress:update',NULL),
    ROW(54,'','删除',3,@start+50,4,NULL,NULL,'partner:supplieraddress:delete',NULL),
    ROW(55,'','启停',3,@start+50,5,NULL,NULL,'partner:supplieraddress:disabled',NULL),
    ROW(56,'','导入',3,@start+50,6,NULL,NULL,'partner:supplieraddress:import',NULL),
    ROW(57,'','导出',3,@start+50,7,NULL,NULL,'partner:supplieraddress:export',NULL)
) AS nodes(n,num,title,kind,parent,seq,route,page,perm,glyph)
WHERE NOT EXISTS (SELECT 1 FROM menu m WHERE m.menu_no IN ('BASIC_TRANSPORT','BASIC_DELIVERY_ADDRESS','BASIC_DELIVERY_CATEGORY','BASIC_DELIVERY_COMPANY','PARTNER_SUPPLIER_ADDRESS'));
COMMIT;
