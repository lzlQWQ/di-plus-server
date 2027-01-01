-- 面料加工工序只读核对。升级前必须只有一组有效的面料管理、开发单与查询操作。记录升级前的菜单和布局下一主键。
SELECT r.id AS expected_parent, p.id AS development_page, q.id AS query_action,
       (SELECT COALESCE(MAX(id),0)+1 FROM menu) AS next_menu,
       (SELECT COALESCE(MAX(id),0)+1 FROM support_page_design) AS next_layout
FROM menu r JOIN menu p ON p.parent_id=r.id JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
WHERE r.menu_no='MATERIAL_FABRIC_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
  AND p.menu_no='MATERIAL_DEVELOPMENT' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
  AND p.path='/business/material/development/list' AND p.component='/business/material/development/list.vue'
  AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
  AND q.api_perms='material:development:query' AND q.web_perms=q.api_perms;

-- 升级前无结果，.26 后逐表比对列数/索引数/检查项数，含主键和生成列。
-- material_process 16/7/3，material_process_step 18/5/3，material_process_line 27/6/3，material_process_craft 11/3/2
SELECT t.table_name,t.engine,t.table_collation,
    (SELECT COUNT(*) FROM information_schema.columns c WHERE c.table_schema=t.table_schema AND c.table_name=t.table_name) AS cols,
    (SELECT COUNT(DISTINCT s.index_name) FROM information_schema.statistics s
        WHERE s.table_schema=t.table_schema AND s.table_name=t.table_name) AS indexes_count,
    (SELECT COUNT(*) FROM information_schema.table_constraints k
        WHERE k.table_schema=t.table_schema AND k.table_name=t.table_name AND k.constraint_type='CHECK' AND k.enforced='YES') AS checks_count
FROM information_schema.tables t WHERE t.table_schema=DATABASE()
    AND t.table_name IN ('material_process','material_process_step','material_process_line','material_process_craft')
ORDER BY t.table_name;

-- 新布局、空字典各一条。升级前记录下起始号。
SELECT MAX(id) AS last_dict_id FROM `dict`;
SELECT id,dict_code,dict_name FROM `dict` WHERE LOWER(dict_code)='material_process_craft';
SELECT id,resource_code,revision,update_by,(layout_text='{"fields":[],"actions":[]}') AS empty_layout
FROM support_page_design WHERE LOWER(resource_code)='materialprocess';

-- .27 前无结果，安装后共 17 行，页面排序 9，API 与前端权限均相同，操作的父级和上下文须一致。
SELECT id,parent_id,context_menu_id,menu_type,menu_no,menu_name,sort,path,component,api_perms,web_perms,deleted,disabled_flag,visible_flag
FROM menu WHERE menu_no='MATERIAL_PROCESS'
   OR path='/business/material/process/list' OR component='/business/material/process/list.vue'
   OR (parent_id IN (SELECT id FROM menu WHERE menu_no='MATERIAL_FABRIC_ROOT') AND sort=9)
   OR LOWER(api_perms) LIKE 'material:process:%' OR LOWER(web_perms) LIKE 'material:process:%'
   OR LOWER(api_perms) LIKE 'design:materialprocess:%' OR LOWER(web_perms) LIKE 'design:materialprocess:%'
   OR parent_id IN (SELECT id FROM menu WHERE menu_no='MATERIAL_PROCESS')
ORDER BY id;

-- 脚本不预授权，也不写动态字段值和历史记录。
SELECT
    (SELECT COUNT(*) FROM role_data_scope WHERE data_scope_type=1094) AS role_scope,
    (SELECT COUNT(*) FROM role_field_permission WHERE LOWER(resource_code) LIKE 'materialprocess%') AS role_fields,
    (SELECT COUNT(*) FROM user_direct_permission WHERE LOWER(resource_code) LIKE 'materialprocess%') AS direct_fields,
    (SELECT COUNT(*) FROM open_endpoint WHERE LOWER(route) LIKE '%/material/process%'
        OR LOWER(route) LIKE '%/pagefields/materialprocess%' OR LOWER(CAST(field_rules AS CHAR)) LIKE '%materialprocess%') AS open_grants,
    (SELECT COUNT(*) FROM support_page_value WHERE LOWER(resource_code) LIKE 'materialprocess%') AS stored_values,
    (SELECT COUNT(*) FROM support_page_event WHERE LOWER(resource_code) LIKE 'materialprocess%') AS pending_or_history;

-- 核验预留和已安装的菜单号，不把其他授权解释为本次安装结果。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE menu_no='MATERIAL_PROCESS'),COALESCE(MAX(id),0)+1) AS start_id FROM menu
)
SELECT
    (SELECT COUNT(*) FROM role_menu r JOIN reserved s ON r.menu_id BETWEEN s.start_id AND s.start_id+16) AS role_links,
    (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved s ON u.menu_id BETWEEN s.start_id AND s.start_id+16) AS direct_links;
