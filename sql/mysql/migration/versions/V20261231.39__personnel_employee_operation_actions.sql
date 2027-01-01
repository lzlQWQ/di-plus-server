-- 仅在 .38 完成、严格模式和停写窗口内执行。父项按当前人事考勤目录、业务员工路由、查询及修改动作唯一匹配。
-- 在同一连接中核对连续七个可用主键和原授权，存在冲突立即停止并回滚。不得重放或覆盖任何已有权限。
-- 仅新增菜单动作，不向角色、个人、应用授予权限，不写员工、工序或页面布局。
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
          SELECT 1 FROM menu x WHERE ((x.parent_id=p.id OR x.context_menu_id=p.id) AND (x.sort IN (4,5,6,7,8,9,205)
              OR x.menu_name IN ('查询工序技能','新增工序技能','修改工序技能','删除工序技能','导出工序技能','导入工序技能动态字段','明细列管理')))
            OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(personnel:employee:skillquery|personnel:employee:skilladd|personnel:employee:skillupdate|personnel:employee:skilldelete|personnel:employee:export|personnel:employee:import|design:personnelemployee:rows)[[:space:]]*(,|$)'
            OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(personnel:employee:skillquery|personnel:employee:skilladd|personnel:employee:skillupdate|personnel:employee:skilldelete|personnel:employee:export|personnel:employee:import|design:personnelemployee:rows)[[:space:]]*(,|$)'
      )
      AND NOT EXISTS (SELECT 1 FROM role_menu a WHERE a.menu_id BETWEEN @menu_id+1 AND @menu_id+7)
      AND NOT EXISTS (SELECT 1 FROM user_direct_permission b WHERE b.menu_id BETWEEN @menu_id+1 AND @menu_id+7)
    FOR UPDATE
);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询工序技能',3,@employee_menu,4,'personnel:employee:skillQuery','personnel:employee:skillQuery',@employee_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增工序技能',3,@employee_menu,5,'personnel:employee:skillAdd','personnel:employee:skillAdd',@employee_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改工序技能',3,@employee_menu,6,'personnel:employee:skillUpdate','personnel:employee:skillUpdate',@employee_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','删除工序技能',3,@employee_menu,7,'personnel:employee:skillDelete','personnel:employee:skillDelete',@employee_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出工序技能',3,@employee_menu,8,'personnel:employee:export','personnel:employee:export',@employee_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入工序技能动态字段',3,@employee_menu,9,'personnel:employee:import','personnel:employee:import',@employee_menu,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@employee_menu,205,'design:personnelEmployee:rows','design:personnelEmployee:rows',@employee_menu,1,1,1);
COMMIT;
