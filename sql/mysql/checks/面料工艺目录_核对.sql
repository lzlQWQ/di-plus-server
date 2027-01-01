-- 面料工艺目录只读核对。升级前必须只有一组有效的面料管理、开发单与查询操作。记录升级前的菜单和布局下一主键。
SELECT r.id AS expected_parent, p.id AS development_page, q.id AS query_action,
       (SELECT COALESCE(MAX(id),0)+1 FROM menu) AS next_menu,
       (SELECT COALESCE(MAX(id),0)+1 FROM support_page_design) AS next_layout
FROM menu r JOIN menu p ON p.parent_id=r.id JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
WHERE r.menu_no='MATERIAL_FABRIC_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
  AND p.menu_no='MATERIAL_DEVELOPMENT' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
  AND p.path='/business/material/development/list' AND p.component='/business/material/development/list.vue'
  AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
  AND q.api_perms='material:development:query' AND q.web_perms=q.api_perms;

-- 升级前均为 0，.22 后为 17 列、5 项索引含主键、4 项检查、1 个空布局，.23 不再改动。
SELECT
    (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='material_technique') AS cols,
    (SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics WHERE table_schema=DATABASE()
        AND table_name='material_technique') AS indexes_count,
    (SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema=DATABASE()
        AND table_name='material_technique' AND constraint_type='CHECK') AS checks_count,
    (SELECT COUNT(*) FROM support_page_design WHERE LOWER(resource_code)='materialtechnique') AS layouts_count;

SELECT id,resource_code,revision,update_by,(layout_text='{"fields":[],"actions":[]}') AS empty_layout
FROM support_page_design WHERE LOWER(resource_code)='materialtechnique';

-- .23 之前无结果，安装后按新增编号共 13 行。所有操作的 parent_id 和 context_menu_id 相同，两侧权限码相同。
SELECT id,parent_id,context_menu_id,menu_type,menu_no,menu_name,sort,path,component,api_perms,web_perms,deleted,disabled_flag,visible_flag
FROM menu WHERE menu_no='MATERIAL_TECHNIQUE' OR path='/business/material/technique/list' OR component='/business/material/technique/list.vue'
   OR (parent_id IN (SELECT id FROM menu WHERE menu_no='MATERIAL_FABRIC_ROOT') AND sort=6)
   OR api_perms LIKE 'material:technique:%' OR web_perms LIKE 'material:technique:%'
   OR api_perms LIKE 'design:materialTechnique:%' OR web_perms LIKE 'design:materialTechnique:%'
   OR parent_id IN (SELECT id FROM menu WHERE menu_no='MATERIAL_TECHNIQUE')
ORDER BY id;

-- 安装前后不写授权、业务数据、扩展和通知。原有授权另按升级前备份逐表比对。
SELECT
    (SELECT COUNT(*) FROM role_data_scope WHERE data_scope_type=1089) AS role_scope,
    (SELECT COUNT(*) FROM role_field_permission WHERE LOWER(resource_code) LIKE 'materialtechnique%') AS role_fields,
    (SELECT COUNT(*) FROM user_direct_permission WHERE LOWER(resource_code) LIKE 'materialtechnique%') AS direct_fields,
    (SELECT COUNT(*) FROM open_endpoint WHERE LOWER(route) LIKE '%/material/technique%'
        OR LOWER(route) LIKE '%/pagefields/materialtechnique/%' OR LOWER(CAST(field_rules AS CHAR)) LIKE '%materialtechnique%') AS open_grants,
    (SELECT COUNT(*) FROM support_page_value WHERE LOWER(resource_code)='materialtechnique') AS stored_values,
    (SELECT COUNT(*) FROM support_page_event WHERE LOWER(resource_code)='materialtechnique') AS pending_or_history;

-- .23 执行前检查将分配的 13 个主键是否存在遗留授权。执行后按实际页面主键重新核对，均应为 0。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE menu_no='MATERIAL_TECHNIQUE'),COALESCE(MAX(id),0)+1) AS start_id FROM menu
)
SELECT
    (SELECT COUNT(*) FROM role_menu r JOIN reserved s ON r.menu_id BETWEEN s.start_id AND s.start_id+12) AS role_links,
    (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved s ON u.menu_id BETWEEN s.start_id AND s.start_id+12) AS direct_links;
