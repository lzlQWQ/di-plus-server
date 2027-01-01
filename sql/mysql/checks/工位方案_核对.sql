-- 开始前只读确认父组及派工唯一，记录主键。保留现有数据，不打印员工、制单和设备名称。
SELECT r.id AS expected_parent,p.id AS dispatch_page,a.id AS query_action,
       (SELECT COALESCE(MAX(id),0)+1 FROM menu) AS first_menu,
       (SELECT COALESCE(MAX(id),0)+1 FROM support_page_design) AS first_design
FROM menu r JOIN menu p ON p.parent_id=r.id JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
WHERE r.menu_no='SUPPLY_BOM_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
  AND p.menu_no='DISPATCH_JOB' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
  AND p.path='/business/dispatch/list' AND p.component='/business/dispatch/list.vue'
  AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
  AND a.api_perms='dispatch:job:query' AND a.web_perms=a.api_perms;

-- .28 前无行。之后依次为 18/5/4、16/6/2、18/5/2 和 10/4/1。检查项均须生效。
SELECT t.table_name,
       (SELECT COUNT(*) FROM information_schema.columns c WHERE c.table_schema=t.table_schema AND c.table_name=t.table_name) AS cols,
       (SELECT COUNT(DISTINCT i.index_name) FROM information_schema.statistics i
        WHERE i.table_schema=t.table_schema AND i.table_name=t.table_name) AS indexes_count,
       (SELECT COUNT(*) FROM information_schema.table_constraints k WHERE k.table_schema=t.table_schema AND k.table_name=t.table_name
        AND k.constraint_type='CHECK' AND k.enforced='YES') AS checks_count
FROM information_schema.tables t WHERE t.table_schema=DATABASE()
  AND t.table_name IN ('workstation_equipment','workstation_plan','workstation_line','workstation_dispatch')
ORDER BY FIELD(t.table_name,'workstation_equipment','workstation_plan','workstation_line','workstation_dispatch');

-- .28 前无行，之后两份空布局且 revision、update_by 均为 0。
SELECT id,resource_code,revision,update_by,layout_text='{"fields":[],"actions":[]}' AS empty_layout
FROM support_page_design WHERE LOWER(resource_code) IN ('workstationplan','workstationequipment') ORDER BY id;

-- .29 前无行，之后仅有新增的 32 行。不得复用旧菜单或覆盖已占用排序。
SELECT id,parent_id,context_menu_id,menu_type,menu_no,menu_name,sort,path,component,api_perms,web_perms,deleted,disabled_flag,visible_flag
FROM menu WHERE menu_no IN ('WORKSTATION_PLAN','WORKSTATION_EQUIPMENT')
   OR path LIKE '/business/workstation/%' OR component LIKE '/business/workstation/%'
   OR (parent_id IN (SELECT id FROM menu WHERE menu_no='SUPPLY_BOM_ROOT') AND sort IN (54,56))
   OR api_perms LIKE 'workstation:%' OR web_perms LIKE 'workstation:%'
   OR api_perms LIKE 'design:workstation%' OR web_perms LIKE 'design:workstation%'
   OR parent_id IN (SELECT id FROM menu WHERE menu_no IN ('WORKSTATION_PLAN','WORKSTATION_EQUIPMENT'))
ORDER BY id;

-- 首次部署前后无新角色、个人、应用、字段或范围授权。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE menu_no='WORKSTATION_EQUIPMENT'),COALESCE(MAX(id),0)+1) AS start_id FROM menu
)
SELECT (SELECT COUNT(*) FROM role_menu r JOIN reserved s ON r.menu_id BETWEEN s.start_id AND s.start_id+31) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved s ON u.menu_id BETWEEN s.start_id AND s.start_id+31) AS direct_links,
       (SELECT COUNT(*) FROM role_data_scope WHERE data_scope_type IN (1093,1096)) AS role_scope,
       (SELECT COUNT(*) FROM role_field_permission WHERE LOWER(resource_code) LIKE 'workstation%') AS role_fields,
       (SELECT COUNT(*) FROM user_direct_permission WHERE LOWER(resource_code) LIKE 'workstation%') AS direct_fields,
       (SELECT COUNT(*) FROM open_endpoint WHERE LOWER(route) LIKE '%/workstation/%'
         OR LOWER(route) LIKE '%/pagefields/workstation%' OR LOWER(CAST(field_rules AS CHAR)) LIKE '%workstation%') AS open_grants,
       (SELECT COUNT(*) FROM support_page_value WHERE LOWER(resource_code) LIKE 'workstation%') AS stored_values,
       (SELECT COUNT(*) FROM support_page_event WHERE LOWER(resource_code) LIKE 'workstation%') AS related_events;
