-- 只读前置和结果核对。逐版本先检查当前库、已应用版本、备份和停写窗口，禁止以本文件判定允许执行。
-- .38 前新表数应为 0，之后应为 1，员工和工序源表数应为 2。所有阶段均需严格模式。
SELECT DATABASE() AS current_database, @@sql_mode AS sql_mode,
       (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='personnel_employee_operation') AS detail_table,
       (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name IN ('personnel_employee','process_operation')) AS source_tables;
-- .38 后核对 11 列、一个主键、三个业务索引和三条强制 CHECK。
SELECT ordinal_position,column_name,column_type,is_nullable,column_default,extra,generation_expression
FROM information_schema.columns
WHERE table_schema=DATABASE() AND table_name='personnel_employee_operation' ORDER BY ordinal_position;
SELECT index_name,non_unique,GROUP_CONCAT(column_name ORDER BY seq_in_index) AS columns_used
FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name='personnel_employee_operation' GROUP BY index_name,non_unique ORDER BY index_name;
SELECT t.constraint_name,t.enforced,c.check_clause
FROM information_schema.table_constraints t JOIN information_schema.check_constraints c
  ON c.constraint_schema=t.constraint_schema AND c.constraint_name=t.constraint_name
WHERE t.table_schema=DATABASE() AND t.table_name='personnel_employee_operation' AND t.constraint_type='CHECK'
ORDER BY t.constraint_name;
-- 父项必须恰好一行。迁移脚本主键按 MAX(id) 递增，先核对保留区间，原业务扩展清单的序号不能视作主键。
SELECT p.id AS employee_menu,q.id AS query_action,u.id AS update_action,(SELECT MAX(id) FROM menu) AS last_menu
    FROM menu r JOIN menu p ON p.parent_id=r.id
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
      );
-- .39 前应返回零行。后应仅有七个新动作。父项与上下文一致，前后端权限相等，均可见启用且未删除。
SELECT x.id,x.menu_no,x.menu_name,x.sort,x.menu_type,x.parent_id,x.context_menu_id,x.api_perms,x.web_perms,
       x.perms_type,x.visible_flag,x.disabled_flag,x.deleted
FROM menu p CROSS JOIN menu x WHERE p.menu_no='PERSONNEL_EMPLOYEE' AND (((x.parent_id=p.id OR x.context_menu_id=p.id) AND (x.sort IN (4,5,6,7,8,9,205)
              OR x.menu_name IN ('查询工序技能','新增工序技能','修改工序技能','删除工序技能','导出工序技能','导入工序技能动态字段','明细列管理')))
            OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(personnel:employee:skillquery|personnel:employee:skilladd|personnel:employee:skillupdate|personnel:employee:skilldelete|personnel:employee:export|personnel:employee:import|design:personnelemployee:rows)[[:space:]]*(,|$)'
            OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(personnel:employee:skillquery|personnel:employee:skilladd|personnel:employee:skillupdate|personnel:employee:skilldelete|personnel:employee:export|personnel:employee:import|design:personnelemployee:rows)[[:space:]]*(,|$)')
ORDER BY x.id;
-- 管理员分配前不应有角色、个人关联。仅在 .39 前或刚完成 .39 时核对。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE api_perms='personnel:employee:skillQuery'),COALESCE(MAX(id),0)+1) AS start_id FROM menu
)
SELECT (SELECT COUNT(*) FROM role_menu m JOIN reserved n ON m.menu_id BETWEEN n.start_id AND n.start_id+6) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved n ON u.menu_id BETWEEN n.start_id AND n.start_id+6) AS direct_links;
