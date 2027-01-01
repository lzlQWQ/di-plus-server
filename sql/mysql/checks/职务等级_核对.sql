-- 仅核对对象、字段、菜单和授权计数，不读取人员、职务等级、薪资或其他业务行。
-- .45 前两新表和布局应为 0，源表数为 1，严格模式开启。仅原开发 di_plus。
SELECT DATABASE() AS current_database, @@sql_mode AS sql_mode,
       (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name IN ('personnel_grade','personnel_employee_grade')) AS grade_tables,
       (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='personnel_employee') AS employee_table,
       (SELECT COUNT(*) FROM support_page_design WHERE LOWER(resource_code)='personnelgrade') AS layouts;
-- .45 后档案 16 列、5 索引、3 个 CHECK，历史 15 列、4 索引、3 个 CHECK，检查标准表选项和布局。
SELECT table_name,engine,table_collation FROM information_schema.tables
WHERE table_schema=DATABASE() AND table_name IN ('personnel_grade','personnel_employee_grade') ORDER BY table_name;
SELECT table_name,ordinal_position,column_name,column_type,is_nullable,column_default,extra,generation_expression
FROM information_schema.columns
WHERE table_schema=DATABASE() AND table_name IN ('personnel_grade','personnel_employee_grade') ORDER BY table_name,ordinal_position;
SELECT table_name,index_name,non_unique,GROUP_CONCAT(column_name ORDER BY seq_in_index) AS columns_used
FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name IN ('personnel_grade','personnel_employee_grade')
GROUP BY table_name,index_name,non_unique ORDER BY table_name,index_name;
SELECT t.table_name,t.constraint_name,t.enforced,c.check_clause FROM information_schema.table_constraints t
JOIN information_schema.check_constraints c ON c.constraint_schema=t.constraint_schema AND c.constraint_name=t.constraint_name
WHERE t.table_schema=DATABASE() AND t.table_name IN ('personnel_grade','personnel_employee_grade') AND t.constraint_type='CHECK'
ORDER BY t.table_name,t.constraint_name;
SELECT COUNT(*) AS grade_layouts,COUNT(CASE WHEN resource_code='personnelGrade'
       AND JSON_LENGTH(layout_text)=2 AND JSON_TYPE(JSON_EXTRACT(layout_text,'$.fields'))='ARRAY'
       AND JSON_LENGTH(layout_text,'$.fields')=0 AND JSON_TYPE(JSON_EXTRACT(layout_text,'$.actions'))='ARRAY'
       AND JSON_LENGTH(layout_text,'$.actions')=0 THEN 1 END) AS initial_empty_layouts
FROM support_page_design WHERE LOWER(resource_code)='personnelgrade';
-- .46 前父级及原操作唯一，所有下列待占位置与授权计数均为 0。按实际连续十九个新主键复核。
SELECT r.id AS root_id,p.id AS employee_id,q.id AS query_id,u.id AS update_id,
       (SELECT MAX(id) FROM menu) AS menu_upper_bound
FROM menu r JOIN menu p ON p.parent_id=r.id
JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
JOIN menu u ON u.parent_id=p.id AND u.context_menu_id=p.id
WHERE r.menu_no='PERSONNEL_ROOT' AND r.menu_type=1 AND r.parent_id=0
  AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
  AND p.menu_no='PERSONNEL_EMPLOYEE' AND p.menu_type=2 AND p.sort=10
  AND p.path='/business/personnel/employee/list' AND p.component='/business/personnel/employee/list.vue'
  AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.frame_flag=0
  AND q.menu_type=3 AND q.perms_type=1 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1
  AND q.api_perms='personnel:employee:query' AND q.web_perms=q.api_perms
  AND u.menu_type=3 AND u.perms_type=1 AND u.deleted=0 AND u.disabled_flag=0 AND u.visible_flag=1
  AND u.api_perms='personnel:employee:update' AND u.web_perms=u.api_perms;
WITH last_id AS (SELECT COALESCE(MAX(id),0) AS hi FROM menu)
SELECT (SELECT COUNT(*) FROM menu x JOIN menu p ON (x.parent_id=p.id OR x.context_menu_id=p.id)
        WHERE p.menu_no='PERSONNEL_EMPLOYEE' AND (x.sort IN (10,11,12,13) OR x.menu_name IN ('查询职务等级', '关联职务等级', '解除职务等级', '导出职务等级'))) AS employee_conflicts,
       (SELECT COUNT(*) FROM menu x JOIN menu r ON x.parent_id=r.id
        WHERE r.menu_no='PERSONNEL_ROOT' AND (x.sort=15 OR x.menu_name='职务等级')) AS root_conflicts,
       (SELECT COUNT(*) FROM menu x WHERE LOWER(x.menu_no)='personnel_grade' OR LOWER(x.path)='/business/personnel/grade/list'
        OR LOWER(x.component)='/business/personnel/grade/list.vue' OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(personnel:grade:query|personnel:grade:add|personnel:grade:update|personnel:grade:delete|personnel:grade:export|personnel:grade:availability|personnel:grade:salary|design:personnelgrade:edit|design:personnelgrade:fields|design:personnelgrade:layout|design:personnelgrade:required|design:personnelgrade:buttons|design:personnelgrade:remove|design:personnelgrade:publish|personnel:employee:gradequery|personnel:employee:gradeassign|personnel:employee:graderelease|personnel:employee:gradeexport)[[:space:]]*(,|$)'
        OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(personnel:grade:query|personnel:grade:add|personnel:grade:update|personnel:grade:delete|personnel:grade:export|personnel:grade:availability|personnel:grade:salary|design:personnelgrade:edit|design:personnelgrade:fields|design:personnelgrade:layout|design:personnelgrade:required|design:personnelgrade:buttons|design:personnelgrade:remove|design:personnelgrade:publish|personnel:employee:gradequery|personnel:employee:gradeassign|personnel:employee:graderelease|personnel:employee:gradeexport)[[:space:]]*(,|$)') AS key_conflicts,
       (SELECT COUNT(*) FROM role_menu a WHERE a.menu_id BETWEEN last_id.hi+1 AND last_id.hi+19) AS future_roles,
       (SELECT COUNT(*) FROM user_direct_permission b WHERE b.menu_id BETWEEN last_id.hi+1 AND last_id.hi+19) AS future_direct
FROM last_id;
-- .46 后职务等级页面一行，动作十八行均 matches_total=1，角色和个人新增授权为 0。
SELECT m.id,m.menu_no,m.menu_name,m.sort,m.path,m.component,r.menu_no AS root_code,
       (SELECT COUNT(*) FROM role_menu a WHERE a.menu_id=m.id) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission b WHERE b.menu_id=m.id) AS direct_links
FROM menu m JOIN menu r ON r.id=m.parent_id
WHERE r.menu_no='PERSONNEL_ROOT' AND m.menu_no='PERSONNEL_GRADE' AND m.menu_name='职务等级'
  AND m.path='/business/personnel/grade/list' AND m.component='/business/personnel/grade/list.vue'
  AND m.menu_type=2 AND m.sort=15 AND m.deleted=0 AND m.disabled_flag=0 AND m.visible_flag=1;
WITH expected AS (
  SELECT '查询' AS label, 1 AS place, 'personnel:grade:query' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '新增' AS label, 2 AS place, 'personnel:grade:add' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '修改' AS label, 3 AS place, 'personnel:grade:update' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '删除' AS label, 4 AS place, 'personnel:grade:delete' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '导出' AS label, 5 AS place, 'personnel:grade:export' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '启停' AS label, 6 AS place, 'personnel:grade:availability' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '查看薪资' AS label, 7 AS place, 'personnel:grade:salary' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '编辑页面' AS label, 200 AS place, 'design:personnelGrade:edit' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '字段管理' AS label, 201 AS place, 'design:personnelGrade:fields' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '布局管理' AS label, 202 AS place, 'design:personnelGrade:layout' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '必填管理' AS label, 203 AS place, 'design:personnelGrade:required' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '按钮管理' AS label, 204 AS place, 'design:personnelGrade:buttons' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '删除动态字段' AS label, 206 AS place, 'design:personnelGrade:remove' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '发布页面' AS label, 207 AS place, 'design:personnelGrade:publish' AS perm, 'PERSONNEL_GRADE' AS parent_code
  UNION ALL SELECT '查询职务等级' AS label, 10 AS place, 'personnel:employee:gradeQuery' AS perm, 'PERSONNEL_EMPLOYEE' AS parent_code
  UNION ALL SELECT '关联职务等级' AS label, 11 AS place, 'personnel:employee:gradeAssign' AS perm, 'PERSONNEL_EMPLOYEE' AS parent_code
  UNION ALL SELECT '解除职务等级' AS label, 12 AS place, 'personnel:employee:gradeRelease' AS perm, 'PERSONNEL_EMPLOYEE' AS parent_code
  UNION ALL SELECT '导出职务等级' AS label, 13 AS place, 'personnel:employee:gradeExport' AS perm, 'PERSONNEL_EMPLOYEE' AS parent_code
)
SELECT e.parent_code,e.place,e.label,e.perm,COUNT(x.id) AS matches_total,
       COUNT(CASE WHEN EXISTS (SELECT 1 FROM role_menu a WHERE a.menu_id=x.id) THEN 1 END) AS role_links,
       COUNT(CASE WHEN EXISTS (SELECT 1 FROM user_direct_permission b WHERE b.menu_id=x.id) THEN 1 END) AS direct_links
FROM expected e LEFT JOIN menu p ON p.menu_no=e.parent_code AND p.deleted=0 AND p.menu_type=2
LEFT JOIN menu x ON x.parent_id=p.id AND x.context_menu_id=p.id AND x.menu_type=3 AND x.perms_type=1
 AND x.api_perms=e.perm AND x.web_perms=e.perm AND x.menu_name=e.label AND x.sort=e.place
 AND x.deleted=0 AND x.disabled_flag=0 AND x.visible_flag=1
GROUP BY e.parent_code,e.place,e.label,e.perm ORDER BY e.parent_code,e.place;
