-- 新增入口，不向现有角色自动授予权限。
START TRANSACTION;
SET @open_root=(SELECT id FROM menu WHERE menu_no='SYSTEM_ROOT');
SET @open_page=(SELECT MAX(id)+1 FROM menu);
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by) VALUES
(@open_page,'OPEN_PLATFORM','开放平台',2,@open_root,95,'/system/openapi/list','/system/openapi/list.vue','ApiOutlined',NULL,NULL,NULL,1,1,1),
(@open_page+1,'','查看应用',3,@open_page,1,NULL,NULL,NULL,'open:app:query','open:app:query',@open_page,1,1,1),
(@open_page+2,'','新建应用',3,@open_page,2,NULL,NULL,NULL,'open:app:add','open:app:add',@open_page,1,1,1),
(@open_page+3,'','修改配置',3,@open_page,3,NULL,NULL,NULL,'open:app:update','open:app:update',@open_page,1,1,1),
(@open_page+4,'','签发密钥',3,@open_page,4,NULL,NULL,NULL,'open:app:issue','open:app:issue',@open_page,1,1,1),
(@open_page+5,'','轮换密钥',3,@open_page,5,NULL,NULL,NULL,'open:app:rotate','open:app:rotate',@open_page,1,1,1),
(@open_page+6,'','停用应用',3,@open_page,6,NULL,NULL,NULL,'open:app:disable','open:app:disable',@open_page,1,1,1),
(@open_page+7,'','启用应用',3,@open_page,7,NULL,NULL,NULL,'open:app:enable','open:app:enable',@open_page,1,1,1),
(@open_page+8,'','配置接口授权',3,@open_page,8,NULL,NULL,NULL,'open:app:grant','open:app:grant',@open_page,1,1,1),
(@open_page+9,'','查看调用日志',3,@open_page,9,NULL,NULL,NULL,'open:app:logs','open:app:logs',@open_page,1,1,1),
(@open_page+10,'','查看接口文档',3,@open_page,10,NULL,NULL,NULL,'open:app:catalog','open:app:catalog',@open_page,1,1,1);
COMMIT;
