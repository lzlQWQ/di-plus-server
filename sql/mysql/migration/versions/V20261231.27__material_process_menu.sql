-- 同一会话完成，先用对应检查脚本确认上级、排序、权限业务键和预留编号。保持菜单与授权停写。
-- 依赖面料管理内有效的面料开发单、查询操作与本模块结构和空布局，不预授角色、个人或应用，不可重放。
START TRANSACTION;
SET @material_fabric_root = (
    SELECT r.id FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE r.menu_no='MATERIAL_FABRIC_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='MATERIAL_DEVELOPMENT' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/material/development/list' AND p.component='/business/material/development/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:development:query' AND a.web_perms=a.api_perms
    FOR UPDATE
);
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'MATERIAL_PROCESS','面料加工工序',2,@material_fabric_root,9,'/business/material/process/list','/business/material/process/list.vue','BookOutlined',1,1,1);
SET @material_process = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@material_process,1,'material:process:query','material:process:query',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@material_process,2,'material:process:add','material:process:add',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@material_process,3,'material:process:update','material:process:update',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@material_process,4,'material:process:delete','material:process:delete',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@material_process,5,'material:process:export','material:process:export',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入明细扩展',3,@material_process,6,'material:process:import','material:process:import',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核',3,@material_process,7,'material:process:approve','material:process:approve',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销审核',3,@material_process,8,'material:process:unapprove','material:process:unapprove',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','同步至正式面料',3,@material_process,9,'material:process:transfer','material:process:transfer',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@material_process,200,'design:materialProcess:edit','design:materialProcess:edit',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@material_process,201,'design:materialProcess:fields','design:materialProcess:fields',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@material_process,202,'design:materialProcess:layout','design:materialProcess:layout',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@material_process,203,'design:materialProcess:required','design:materialProcess:required',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@material_process,204,'design:materialProcess:buttons','design:materialProcess:buttons',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@material_process,206,'design:materialProcess:remove','design:materialProcess:remove',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@material_process,207,'design:materialProcess:publish','design:materialProcess:publish',@material_process,1,1,1);
COMMIT;
