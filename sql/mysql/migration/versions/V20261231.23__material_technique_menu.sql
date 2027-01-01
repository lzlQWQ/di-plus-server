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
VALUES (@menu_id,'MATERIAL_TECHNIQUE','面料工艺目录',2,@material_fabric_root,6,'/business/material/technique/list','/business/material/technique/list.vue','BookOutlined',1,1,1);
SET @material_technique = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@material_technique,1,'material:technique:query','material:technique:query',@material_technique,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@material_technique,2,'material:technique:add','material:technique:add',@material_technique,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@material_technique,3,'material:technique:update','material:technique:update',@material_technique,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@material_technique,4,'material:technique:delete','material:technique:delete',@material_technique,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@material_technique,5,'material:technique:export','material:technique:export',@material_technique,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@material_technique,200,'design:materialTechnique:edit','design:materialTechnique:edit',@material_technique,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@material_technique,201,'design:materialTechnique:fields','design:materialTechnique:fields',@material_technique,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@material_technique,202,'design:materialTechnique:layout','design:materialTechnique:layout',@material_technique,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@material_technique,203,'design:materialTechnique:required','design:materialTechnique:required',@material_technique,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@material_technique,204,'design:materialTechnique:buttons','design:materialTechnique:buttons',@material_technique,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@material_technique,206,'design:materialTechnique:remove','design:materialTechnique:remove',@material_technique,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@material_technique,207,'design:materialTechnique:publish','design:materialTechnique:publish',@material_technique,1,1,1);
COMMIT;
