-- 仅登记操作点，不分配给任何角色。
START TRANSACTION;
SET @hook_id=(SELECT COALESCE(MAX(id),0) FROM menu);
SET @hook_id=@hook_id+1;
SET @hook_parent=(SELECT id FROM menu WHERE menu_no='SYSTEM_ROOT' AND deleted=0);
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES(@hook_id,'SYSTEM_WEBHOOK','Webhook 管理',2,@hook_parent,96,'/system/webhook/list','/system/webhook/list.vue','ApiOutlined',1,1,1);
SET @hook_page=@hook_id;
SET @hook_id=@hook_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES(@hook_id,'','查询配置',3,@hook_page,1,'system:webhook:query','system:webhook:query',@hook_page,1,1,1);
SET @hook_id=@hook_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES(@hook_id,'','新增配置',3,@hook_page,2,'system:webhook:add','system:webhook:add',@hook_page,1,1,1);
SET @hook_id=@hook_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES(@hook_id,'','修改配置',3,@hook_page,3,'system:webhook:update','system:webhook:update',@hook_page,1,1,1);
SET @hook_id=@hook_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES(@hook_id,'','启停配置',3,@hook_page,4,'system:webhook:status','system:webhook:status',@hook_page,1,1,1);
SET @hook_id=@hook_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES(@hook_id,'','绑定按钮',3,@hook_page,5,'system:webhook:bind','system:webhook:bind',@hook_page,1,1,1);
SET @hook_id=@hook_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES(@hook_id,'','调用 Webhook',3,@hook_page,6,'system:webhook:send','system:webhook:send',@hook_page,1,1,1);
SET @hook_id=@hook_id+1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES(@hook_id,'','查询投递日志',3,@hook_page,7,'system:webhook:logs','system:webhook:logs',@hook_page,1,1,1);
COMMIT;
