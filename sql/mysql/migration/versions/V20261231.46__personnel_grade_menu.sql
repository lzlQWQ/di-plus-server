-- V20261231.46 仅新增职务等级、档案动作与业务员工关联动作。须先验收 .45，独占同一连接并保持严格模式。
-- 核对人员入口、空闲顺位、连续十九个主键和授权残留。出现偏差立即停止并回滚，不重放，不分配角色、个人或应用授权。
START TRANSACTION;
SET @menu_id = (SELECT COALESCE(MAX(id),0) FROM menu);
SET @employee_menu = (
    SELECT p.id FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    JOIN menu u ON u.parent_id=p.id AND u.context_menu_id=p.id
    WHERE r.menu_no='PERSONNEL_ROOT' AND r.menu_type=1 AND r.parent_id=0
      AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='PERSONNEL_EMPLOYEE' AND p.menu_type=2 AND p.sort=10
      AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.frame_flag=0
      AND p.path='/business/personnel/employee/list' AND p.component='/business/personnel/employee/list.vue'
      AND q.menu_type=3 AND q.perms_type=1 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1
      AND q.api_perms='personnel:employee:query' AND q.web_perms=q.api_perms
      AND u.menu_type=3 AND u.perms_type=1 AND u.deleted=0 AND u.disabled_flag=0 AND u.visible_flag=1
      AND u.api_perms='personnel:employee:update' AND u.web_perms=u.api_perms
      AND NOT EXISTS (
          SELECT 1 FROM menu a WHERE (a.id<>p.id AND (LOWER(a.menu_no)='personnel_employee'
                 OR LOWER(a.path)=LOWER(p.path) OR LOWER(a.component)=LOWER(p.component)))
            OR (a.id<>r.id AND LOWER(a.menu_no)='personnel_root')
      )
      AND NOT EXISTS (
          SELECT 1 FROM menu x WHERE ((x.parent_id=p.id OR x.context_menu_id=p.id)
                    AND (x.sort IN (10,11,12,13) OR x.menu_name IN ('查询职务等级', '关联职务等级', '解除职务等级', '导出职务等级')))
            OR (x.parent_id=r.id AND (x.sort=15 OR x.menu_name='职务等级'))
            OR LOWER(x.menu_no)='personnel_grade' OR LOWER(x.path)='/business/personnel/grade/list'
            OR LOWER(x.component)='/business/personnel/grade/list.vue'
            OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(personnel:grade:query|personnel:grade:add|personnel:grade:update|personnel:grade:delete|personnel:grade:export|personnel:grade:availability|personnel:grade:salary|design:personnelgrade:edit|design:personnelgrade:fields|design:personnelgrade:layout|design:personnelgrade:required|design:personnelgrade:buttons|design:personnelgrade:remove|design:personnelgrade:publish|personnel:employee:gradequery|personnel:employee:gradeassign|personnel:employee:graderelease|personnel:employee:gradeexport)[[:space:]]*(,|$)'
            OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(personnel:grade:query|personnel:grade:add|personnel:grade:update|personnel:grade:delete|personnel:grade:export|personnel:grade:availability|personnel:grade:salary|design:personnelgrade:edit|design:personnelgrade:fields|design:personnelgrade:layout|design:personnelgrade:required|design:personnelgrade:buttons|design:personnelgrade:remove|design:personnelgrade:publish|personnel:employee:gradequery|personnel:employee:gradeassign|personnel:employee:graderelease|personnel:employee:gradeexport)[[:space:]]*(,|$)'
      )
      AND NOT EXISTS (SELECT 1 FROM role_menu a WHERE a.menu_id BETWEEN @menu_id+1 AND @menu_id+19)
      AND NOT EXISTS (SELECT 1 FROM user_direct_permission b WHERE b.menu_id BETWEEN @menu_id+1 AND @menu_id+19)
    FOR UPDATE
);
SET @personnel_root = (SELECT parent_id FROM menu WHERE id=@employee_menu FOR UPDATE);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'PERSONNEL_GRADE','职务等级',2,@personnel_root,15,'/business/personnel/grade/list','/business/personnel/grade/list.vue','ProfileOutlined',1,1,1);
SET @grade_menu = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@grade_menu,1,'personnel:grade:query','personnel:grade:query',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增',3,@grade_menu,2,'personnel:grade:add','personnel:grade:add',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改',3,@grade_menu,3,'personnel:grade:update','personnel:grade:update',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除',3,@grade_menu,4,'personnel:grade:delete','personnel:grade:delete',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@grade_menu,5,'personnel:grade:export','personnel:grade:export',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','启停',3,@grade_menu,6,'personnel:grade:availability','personnel:grade:availability',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看薪资',3,@grade_menu,7,'personnel:grade:salary','personnel:grade:salary',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑页面',3,@grade_menu,200,'design:personnelGrade:edit','design:personnelGrade:edit',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','字段管理',3,@grade_menu,201,'design:personnelGrade:fields','design:personnelGrade:fields',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','布局管理',3,@grade_menu,202,'design:personnelGrade:layout','design:personnelGrade:layout',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','必填管理',3,@grade_menu,203,'design:personnelGrade:required','design:personnelGrade:required',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按钮管理',3,@grade_menu,204,'design:personnelGrade:buttons','design:personnelGrade:buttons',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除动态字段',3,@grade_menu,206,'design:personnelGrade:remove','design:personnelGrade:remove',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','发布页面',3,@grade_menu,207,'design:personnelGrade:publish','design:personnelGrade:publish',@grade_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询职务等级',3,@employee_menu,10,'personnel:employee:gradeQuery','personnel:employee:gradeQuery',@employee_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','关联职务等级',3,@employee_menu,11,'personnel:employee:gradeAssign','personnel:employee:gradeAssign',@employee_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','解除职务等级',3,@employee_menu,12,'personnel:employee:gradeRelease','personnel:employee:gradeRelease',@employee_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出职务等级',3,@employee_menu,13,'personnel:employee:gradeExport','personnel:employee:gradeExport',@employee_menu,1,1,1);
COMMIT;
