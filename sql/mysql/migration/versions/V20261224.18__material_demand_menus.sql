-- 前置 .17。新增三个入口和独立操作，不变更现有角色授权。验收菜单编号与按钮，失败回滚本事务。
START TRANSACTION;
SET @menu_id=(SELECT COALESCE(MAX(id),0) FROM menu);
SET @material=(SELECT id FROM menu WHERE menu_no='MATERIAL_ROOT' AND deleted=0);
SET @orders=(SELECT id FROM menu WHERE menu_no='ORDER_ROOT' AND deleted=0);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'MATERIAL_PLAN','订单物料计划',2,@orders,9,'/business/order/material-plan/list','/business/order/material-plan/list.vue','ProjectOutlined',1,1,1);
SET @current_menu=@menu_id;
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@current_menu,1,'order:materialplan:query','order:materialplan:query',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转申购及直采',3,@current_menu,2,'order:materialplan:transfer','order:materialplan:transfer',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FABRIC_REQUISITION','面料申购单',2,@material,4,'/business/order/fabric-requisition/list','/business/order/fabric-requisition/list.vue','FormOutlined',1,1,1);
SET @current_menu=@menu_id;
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@current_menu,1,'order:fabricrequisition:query','order:fabricrequisition:query',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新单',3,@current_menu,2,'order:fabricrequisition:add','order:fabricrequisition:add',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@current_menu,3,'order:fabricrequisition:update','order:fabricrequisition:update',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@current_menu,4,'order:fabricrequisition:delete','order:fabricrequisition:delete',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@current_menu,5,'order:fabricrequisition:approve','order:fabricrequisition:approve',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','拒绝',3,@current_menu,6,'order:fabricrequisition:reject','order:fabricrequisition:reject',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@current_menu,7,'order:fabricrequisition:unapprove','order:fabricrequisition:unapprove',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@current_menu,8,'order:fabricrequisition:cancel','order:fabricrequisition:cancel',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复',3,@current_menu,9,'order:fabricrequisition:restore','order:fabricrequisition:restore',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结案',3,@current_menu,10,'order:fabricrequisition:close','order:fabricrequisition:close',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反结案',3,@current_menu,11,'order:fabricrequisition:reopen','order:fabricrequisition:reopen',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@current_menu,12,'order:fabricrequisition:import','order:fabricrequisition:import',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@current_menu,13,'order:fabricrequisition:export','order:fabricrequisition:export',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转采购',3,@current_menu,14,'order:fabricrequisition:transfer','order:fabricrequisition:transfer',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'ACCESSORY_REQUISITION','辅料申购单',2,@material,5,'/business/order/accessory-requisition/list','/business/order/accessory-requisition/list.vue','FormOutlined',1,1,1);
SET @current_menu=@menu_id;
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@current_menu,1,'order:accessoryrequisition:query','order:accessoryrequisition:query',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新单',3,@current_menu,2,'order:accessoryrequisition:add','order:accessoryrequisition:add',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@current_menu,3,'order:accessoryrequisition:update','order:accessoryrequisition:update',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@current_menu,4,'order:accessoryrequisition:delete','order:accessoryrequisition:delete',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@current_menu,5,'order:accessoryrequisition:approve','order:accessoryrequisition:approve',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','拒绝',3,@current_menu,6,'order:accessoryrequisition:reject','order:accessoryrequisition:reject',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反审核',3,@current_menu,7,'order:accessoryrequisition:unapprove','order:accessoryrequisition:unapprove',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','作废',3,@current_menu,8,'order:accessoryrequisition:cancel','order:accessoryrequisition:cancel',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复',3,@current_menu,9,'order:accessoryrequisition:restore','order:accessoryrequisition:restore',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','结案',3,@current_menu,10,'order:accessoryrequisition:close','order:accessoryrequisition:close',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','反结案',3,@current_menu,11,'order:accessoryrequisition:reopen','order:accessoryrequisition:reopen',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入',3,@current_menu,12,'order:accessoryrequisition:import','order:accessoryrequisition:import',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@current_menu,13,'order:accessoryrequisition:export','order:accessoryrequisition:export',@current_menu,1,1,1);
SET @menu_id=@menu_id+1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','转采购',3,@current_menu,14,'order:accessoryrequisition:transfer','order:accessoryrequisition:transfer',@current_menu,1,1,1);
COMMIT;
