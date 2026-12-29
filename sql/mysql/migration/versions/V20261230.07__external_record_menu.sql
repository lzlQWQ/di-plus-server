-- 只新增页面与操作声明，不写角色、用户和应用授权。
START TRANSACTION;
SET @external_record_root = (SELECT id FROM menu WHERE menu_no = 'SYSTEM_ROOT' AND deleted = 0);
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'EXTERNAL_RECORD','外部已办记录',2,@external_record_root,97,'/system/external-record/list','/system/external-record/list.vue','FileDoneOutlined',NULL,NULL,NULL,1,1,1);
SET @external_record_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看外部已办',3,@external_record_page,1,NULL,NULL,NULL,'system:externalRecord:query','system:externalRecord:query',@external_record_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','接收外部已办',3,@external_record_page,2,NULL,NULL,NULL,'system:externalRecord:add','system:externalRecord:add',@external_record_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','更正外部已办',3,@external_record_page,3,NULL,NULL,NULL,'system:externalRecord:edit','system:externalRecord:edit',@external_record_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销外部已办',3,@external_record_page,4,NULL,NULL,NULL,'system:externalRecord:withdraw','system:externalRecord:withdraw',@external_record_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu (id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','恢复外部已办',3,@external_record_page,5,NULL,NULL,NULL,'system:externalRecord:restore','system:externalRecord:restore',@external_record_page,1,1,1);
COMMIT;
