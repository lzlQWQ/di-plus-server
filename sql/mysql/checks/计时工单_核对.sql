-- 只读。操作者另行核实当前库、备份和停写计划，不能仅按行数放行。
-- .40 前新表和新布局均为空，之后各一行。严格模式、员工月份和原始来源两个唯一键均须存在。
SELECT DATABASE() AS current_database, @@sql_mode AS sql_mode;
SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='workpay_hours';
SELECT resource_code,layout_text FROM support_page_design WHERE LOWER(resource_code)='workhours';
SELECT table_name,index_name,non_unique,GROUP_CONCAT(column_name ORDER BY seq_in_index) AS columns_used
FROM information_schema.statistics WHERE table_schema=DATABASE() AND
  ((table_name='workpay_sheet' AND index_name='uk_workpay_employee_month') OR
   (table_name='workpay_item' AND index_name='uk_workpay_source'))
GROUP BY table_name,index_name,non_unique ORDER BY table_name;
-- .40 后逐项对照列、主键、六个索引和五个强制 CHECK。
SELECT ordinal_position,column_name,column_type,is_nullable,column_default,extra,generation_expression
FROM information_schema.columns
WHERE table_schema=DATABASE() AND table_name='workpay_hours' ORDER BY ordinal_position;
SELECT index_name,non_unique,GROUP_CONCAT(column_name ORDER BY seq_in_index) AS columns_used
FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name='workpay_hours' GROUP BY index_name,non_unique ORDER BY index_name;
SELECT t.constraint_name,t.enforced,c.check_clause
FROM information_schema.table_constraints t JOIN information_schema.check_constraints c
  ON c.constraint_schema=t.constraint_schema AND c.constraint_name=t.constraint_name
WHERE t.table_schema=DATABASE() AND t.table_name='workpay_hours' AND t.constraint_type='CHECK'
ORDER BY t.constraint_name;

-- 父项须恰有一条。记下原最大菜单号，生产管理父级排序 108 应当空闲。
SELECT r.id AS root_id,p.id AS sheet_page,a.id AS query_action,(SELECT MAX(id) FROM menu) AS last_menu FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE r.menu_no='SUPPLY_BOM_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='WORKPAY_SHEET' AND p.menu_type=2 AND p.sort=110
      AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/workpay/sheet/list' AND p.component='/business/workpay/sheet/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='workpay:sheet:query' AND a.web_perms=a.api_perms;
-- .41 前零行，后只有新页和十七个动作，逐项对照正反向权限、父键、排序、上下文和启用状态。
SELECT x.id,x.menu_no,x.menu_name,x.sort,x.menu_type,x.parent_id,x.context_menu_id,x.path,x.component,x.api_perms,x.web_perms,
       x.perms_type,x.visible_flag,x.disabled_flag,x.deleted
FROM menu x WHERE LOWER(x.menu_no)='work_hours' OR LOWER(x.path)='/business/workpay/hours/list'
   OR LOWER(x.component)='/business/workpay/hours/list.vue'
   OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(workpay:hours:|design:workhours:)'
   OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(workpay:hours:|design:workhours:)'
   OR (x.parent_id IN (SELECT id FROM menu WHERE menu_no='SUPPLY_BOM_ROOT') AND x.sort=108)
   OR x.parent_id IN (SELECT id FROM menu WHERE menu_no='WORK_HOURS')
   OR x.context_menu_id IN (SELECT id FROM menu WHERE menu_no='WORK_HOURS')
ORDER BY x.id;
-- 管理员分配前不应有角色、个人关联。仅在 .41 前或刚完成 .41 时核对。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE menu_no='WORK_HOURS'),COALESCE(MAX(id),0)+1) AS start_id FROM menu
)
SELECT (SELECT COUNT(*) FROM role_menu m JOIN reserved n ON m.menu_id BETWEEN n.start_id AND n.start_id+17) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved n ON u.menu_id BETWEEN n.start_id AND n.start_id+17) AS direct_links;
