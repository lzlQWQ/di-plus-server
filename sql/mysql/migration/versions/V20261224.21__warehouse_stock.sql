-- 依赖 .20。独立的库存查询权，未授仓库的普通账号没有可查批次。
START TRANSACTION;
SET @root=(SELECT id FROM menu WHERE menu_no='SUPPLY_RECEIPT_ROOT');
SET @i=(SELECT MAX(id)+1 FROM menu);
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by) VALUES (@i,'SUPPLY_INVENTORY','库存台账',2,@root,20,'/business/supply/inventory/list','/business/supply/inventory/list.vue','ProfileOutlined',NULL,NULL,NULL,1,1,1);
SET @p=@i;
SET @i=@i+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by) VALUES (@i,'','查询',3,@p,1,NULL,NULL,NULL,'supply:inbound:inventory','supply:inbound:inventory',@p,1,1,1);
COMMIT;
