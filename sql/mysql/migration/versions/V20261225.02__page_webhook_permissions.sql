-- 仅登记按钮，不向现有角色授予外发权限。
START TRANSACTION;
SET @menu_id=(SELECT COALESCE(MAX(id),0) FROM menu);
SET @parent=(SELECT id FROM menu WHERE menu_no='PRODUCT_ITEM' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@parent,96,'product:item:webhook','product:item:webhook',@parent,1,1,1);
SET @parent=(SELECT id FROM menu WHERE menu_no='MATERIAL_ITEM' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@parent,96,'material:item:webhook','material:item:webhook',@parent,1,1,1);
SET @parent=(SELECT id FROM menu WHERE menu_no='MATERIAL_ACCESSORY' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','调用 Webhook',3,@parent,96,'material:accessory:webhook','material:accessory:webhook',@parent,1,1,1);
COMMIT;
