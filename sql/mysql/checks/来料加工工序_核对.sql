-- 来料加工工序只读核对。升级前工序档案、外发工序、查询操作必须只有一组。
SELECT r.id AS expected_parent, p.id AS process_page, a.id AS query_action,
       (SELECT COALESCE(MAX(id),0)+1 FROM menu) AS next_menu,
       (SELECT COALESCE(MAX(id),0)+1 FROM support_page_design) AS next_layout
FROM menu r JOIN menu p ON p.parent_id=r.id JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
WHERE r.menu_no='ARCHIVE_PROCESS_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
  AND p.menu_no='PROCESS_OUTSOURCE' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
  AND p.path='/business/process/outsource/list' AND p.component='/business/process/outsource/list.vue'
  AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
  AND a.api_perms='process:outsource:query' AND a.web_perms=a.api_perms;

-- .32 前下列结果为空，.32 后两张表分别 13、14 列，含主键共 5、4 个索引，各 2 条检查约束。
SELECT c.table_name, COUNT(*) AS column_count,
       (SELECT COUNT(DISTINCT s.index_name) FROM information_schema.statistics s
        WHERE s.table_schema=DATABASE() AND s.table_name=c.table_name) AS indexes,
       (SELECT COUNT(*) FROM information_schema.table_constraints t
        WHERE t.table_schema=DATABASE() AND t.table_name=c.table_name AND t.constraint_type='CHECK') AS checks_count
FROM information_schema.columns c
WHERE c.table_schema=DATABASE() AND c.table_name IN ('process_incoming','stock_incoming_process')
GROUP BY c.table_name;

-- 空布局原为 0，.32 后应为 1。历史单据总数在停写升级期间不变。
SELECT (SELECT COUNT(*) FROM support_page_design WHERE resource_code='processIncoming') AS layouts,
       (SELECT COUNT(*) FROM stock_incoming) AS original_incoming_records;

-- .33 前应为零行，包括停用及历史权限键。之后仅有一个页面和 13 项操作，页面父级和排序需逐项核准。
SELECT m.id,m.menu_no,m.menu_type,m.parent_id,m.sort,m.path,m.component,m.api_perms,m.web_perms,m.context_menu_id,m.deleted
FROM menu m LEFT JOIN menu r ON r.id=m.parent_id
WHERE m.menu_no='PROCESS_INCOMING' OR m.path='/business/process/incoming/list'
   OR (r.menu_no='ARCHIVE_PROCESS_ROOT' AND m.sort=50 AND m.deleted=0)
   OR m.api_perms LIKE 'process:incoming:%' OR m.web_perms LIKE 'process:incoming:%'
   OR m.api_perms LIKE 'design:processIncoming:%' OR m.web_perms LIKE 'design:processIncoming:%'
ORDER BY m.id;

-- 新菜单没有预授角色，执行后仍应为 0。个人授权和开放应用按同一权限键清单另核。
SELECT COUNT(*) AS existing_role_grants FROM role_menu rm JOIN menu m ON m.id=rm.menu_id
WHERE m.menu_no='PROCESS_INCOMING' OR m.api_perms LIKE 'process:incoming:%' OR m.api_perms LIKE 'design:processIncoming:%';
