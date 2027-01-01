-- 材质图册只读核对。升级前必须只有一组有效的面料管理、开发单与查询操作。记录升级前的菜单和布局下一主键。
SELECT r.id AS expected_parent, p.id AS development_page, q.id AS query_action,
       (SELECT COALESCE(MAX(id),0)+1 FROM menu) AS next_menu,
       (SELECT COALESCE(MAX(id),0)+1 FROM support_page_design) AS next_layout
FROM menu r JOIN menu p ON p.parent_id=r.id JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
WHERE r.menu_no='MATERIAL_FABRIC_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
  AND p.menu_no='MATERIAL_DEVELOPMENT' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
  AND p.path='/business/material/development/list' AND p.component='/business/material/development/list.vue'
  AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
  AND q.api_perms='material:development:query' AND q.web_perms=q.api_perms;

-- 新增两张独立档案。安装前都没有结果。安装后各 15 列、5 个索引含主键、3 项强制检查。
SELECT t.table_name,t.engine,t.table_collation,
    (SELECT COUNT(*) FROM information_schema.columns c WHERE c.table_schema=t.table_schema AND c.table_name=t.table_name) AS cols,
    (SELECT COUNT(DISTINCT s.index_name) FROM information_schema.statistics s
        WHERE s.table_schema=t.table_schema AND s.table_name=t.table_name) AS indexes_count,
    (SELECT COUNT(*) FROM information_schema.table_constraints k
        WHERE k.table_schema=t.table_schema AND k.table_name=t.table_name AND k.constraint_type='CHECK' AND k.enforced='YES') AS checks_count
FROM information_schema.tables t WHERE t.table_schema=DATABASE()
    AND t.table_name IN ('material_gallery_category','material_gallery') ORDER BY t.table_name;

-- 原布局原样保留。升级前为空，.24 后新增两个空布局且两个版本、更新人均为 0。
SELECT id,resource_code,revision,update_by,(layout_text='{"fields":[],"actions":[]}') AS empty_layout
FROM support_page_design WHERE LOWER(resource_code) IN ('materialgallery','materialgallerycategory') ORDER BY id;

-- 菜单号、路径、排序和操作均无占用，.25 后 30 行。分类先行，所有操作均须双权限一致且同页上下文。
SELECT id,parent_id,context_menu_id,menu_type,menu_no,menu_name,sort,path,component,api_perms,web_perms,deleted,disabled_flag,visible_flag
FROM menu WHERE menu_no IN ('MATERIAL_GALLERY','MATERIAL_GALLERY_CATEGORY')
   OR path IN ('/business/material/gallery/list','/business/material/gallery-category/list')
   OR component IN ('/business/material/gallery/list.vue','/business/material/gallery-category/list.vue')
   OR (parent_id IN (SELECT id FROM menu WHERE menu_no='MATERIAL_FABRIC_ROOT') AND sort IN (7,8))
   OR LOWER(api_perms) LIKE 'material:gallery:%' OR LOWER(web_perms) LIKE 'material:gallery:%'
   OR LOWER(api_perms) LIKE 'material:gallerycategory:%' OR LOWER(web_perms) LIKE 'material:gallerycategory:%'
   OR LOWER(api_perms) LIKE 'design:materialgallery%' OR LOWER(web_perms) LIKE 'design:materialgallery%'
   OR parent_id IN (SELECT id FROM menu WHERE menu_no IN ('MATERIAL_GALLERY','MATERIAL_GALLERY_CATEGORY'))
ORDER BY id;

-- 新增号段、私有目录和两类扩展在升级之前不得已被占用，升级不写这些表。
SELECT
    (SELECT COUNT(*) FROM file WHERE folder_type=18 OR LOWER(file_key) LIKE 'private/material/gallery/%') AS gallery_files,
    (SELECT COUNT(*) FROM role_data_scope WHERE data_scope_type IN (1090,1091)) AS role_scope,
    (SELECT COUNT(*) FROM role_field_permission WHERE LOWER(resource_code) LIKE 'materialgallery%') AS role_fields,
    (SELECT COUNT(*) FROM user_direct_permission WHERE LOWER(resource_code) LIKE 'materialgallery%') AS direct_fields,
    (SELECT COUNT(*) FROM open_endpoint WHERE LOWER(route) LIKE '%/material/gallery%'
        OR LOWER(route) LIKE '%/pagefields/materialgallery%' OR LOWER(CAST(field_rules AS CHAR)) LIKE '%materialgallery%') AS open_grants,
    (SELECT COUNT(*) FROM support_page_value WHERE LOWER(resource_code) LIKE 'materialgallery%') AS stored_values,
    (SELECT COUNT(*) FROM support_page_event WHERE LOWER(resource_code) LIKE 'materialgallery%') AS pending_or_history;

-- 升级前核对未来菜单号，升级后核对实际安装号。既有角色和人员授权要另按备份整体比对。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE menu_no='MATERIAL_GALLERY_CATEGORY'),COALESCE(MAX(id),0)+1) AS start_id FROM menu
)
SELECT
    (SELECT COUNT(*) FROM role_menu r JOIN reserved s ON r.menu_id BETWEEN s.start_id AND s.start_id+29) AS role_links,
    (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved s ON u.menu_id BETWEEN s.start_id AND s.start_id+29) AS direct_links;
