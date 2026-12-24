-- 依赖 .21。自动成品仓关联使用独立客户键，其他仓库保留 NULL。
ALTER TABLE supply_record
  ADD COLUMN customer_id bigint unsigned DEFAULT NULL COMMENT '自动成品仓所属客户',
  ADD UNIQUE KEY uk_supply_customer_warehouse(customer_id);
START TRANSACTION;
SET @p=(SELECT id FROM menu WHERE menu_no='SUPPLY_WAREHOUSE');
SET @i=(SELECT MAX(id)+1 FROM menu);
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by) VALUES (@i,'','客户建成品仓',3,@p,9,NULL,NULL,NULL,'supply:warehouse:customer','supply:warehouse:customer',@p,1,1,1);
COMMIT;
