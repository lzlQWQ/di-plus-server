-- 全部检查只读。.53 已完成、.54 前目标表不存在、.55 前目标表为空且无同名/同序/同权或悬空授权。
-- 校验已备份，使用严格模式。在原单和程序均未开放写入前逐项核对版本、结构、权限和摘要。
SELECT DATABASE() AS db_name, @@session.sql_mode AS session_mode;
-- 前置原表及列，版单和款号状态、款码主键及状态、编码、来源和名称均须与结构文档一致。
SELECT TABLE_NAME,COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE,COLLATION_NAME
FROM information_schema.columns WHERE table_schema=DATABASE()
  AND ((table_name='product_pattern' AND column_name IN ('id','item_id','kind','approved','ie_approved','version','deleted'))
    OR (table_name='product_item' AND column_name IN ('id','code','owner_set_id','disabled_flag','version','deleted'))
    OR (table_name='product_item_size' AND column_name IN ('id','item_id','size_id','code','name','disabled_flag','version','deleted')))
ORDER BY table_name,ordinal_position;
-- .54 前全部为空，.54 后表 1、字段 13、索引 3 组、约束 2 个检查且无物理外键。
SELECT TABLE_NAME,ENGINE,TABLE_COLLATION,TABLE_COMMENT FROM information_schema.tables
WHERE table_schema=DATABASE() AND table_name='product_pattern_size_ratio';
SELECT ORDINAL_POSITION,COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE,COLUMN_DEFAULT,COLLATION_NAME,COLUMN_COMMENT
FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='product_pattern_size_ratio'
ORDER BY ordinal_position;
SELECT INDEX_NAME,NON_UNIQUE,SEQ_IN_INDEX,COLUMN_NAME FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name='product_pattern_size_ratio' ORDER BY index_name,seq_in_index;
SELECT t.CONSTRAINT_NAME,t.CONSTRAINT_TYPE,t.ENFORCED,c.CHECK_CLAUSE
FROM information_schema.table_constraints t LEFT JOIN information_schema.check_constraints c
  ON c.constraint_schema=t.constraint_schema AND c.constraint_name=t.constraint_name
WHERE t.table_schema=DATABASE() AND t.table_name='product_pattern_size_ratio' ORDER BY t.constraint_name;
-- 页面链必须唯一。旧导入为动态字段动作，须保留，不能换名复用。
SELECT r.id AS root_id,p.id AS page_id,q.id AS query_id,e.id AS update_id,c.id AS fields_import_id,
       a.id AS copy_ie_id,(SELECT COALESCE(MAX(id),0) FROM menu) AS last_menu
    FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    JOIN menu c ON c.parent_id=p.id AND c.context_menu_id=p.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE r.menu_no='DEVELOPMENT_ROOT' AND r.menu_type=1 AND r.disabled_flag=0 AND r.visible_flag=1 AND r.deleted=0
      AND p.menu_no='PRODUCT_PATTERN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/pattern/list' AND p.component='/business/product/pattern/list.vue'
      AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
      AND q.sort=1 AND q.api_perms='product:pattern:query' AND q.web_perms=q.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.sort=3 AND e.api_perms='product:pattern:update' AND e.web_perms=e.api_perms
      AND c.menu_type=3 AND c.deleted=0 AND c.disabled_flag=0 AND c.visible_flag=1 AND c.perms_type=1
      AND c.sort=12 AND c.api_perms='product:pattern:import' AND c.web_perms=c.api_perms
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.sort=15 AND a.api_perms='product:pattern:copyIe' AND a.web_perms=a.api_perms;
-- .55 前 0 行，后 1 行，须为原页面子动作 16 且可见、启用。
SELECT x.id,x.menu_name,x.menu_no,x.parent_id,x.context_menu_id,x.menu_type,x.sort,x.perms_type,
       x.api_perms,x.web_perms,x.deleted,x.disabled_flag,x.visible_flag
FROM menu x
WHERE LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*product:pattern:importsizeratios[[:space:]]*(,|$)'
   OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*product:pattern:importsizeratios[[:space:]]*(,|$)'
   OR ((x.parent_id IN (SELECT id FROM menu WHERE menu_no='PRODUCT_PATTERN')
     OR x.context_menu_id IN (SELECT id FROM menu WHERE menu_no='PRODUCT_PATTERN'))
     AND (x.sort=16 OR x.menu_name='导入版单尺码比'))
ORDER BY x.id LIMIT 20;
-- 初次分配前无任何角色或个人授权。另核开放应用无预授和原菜单、角色、字段快照不变。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE api_perms='product:pattern:importSizeRatios'),COALESCE(MAX(id),0)+1) AS candidate_id FROM menu
)
SELECT (SELECT COUNT(*) FROM role_menu m JOIN reserved n ON m.menu_id=n.candidate_id) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved n ON u.menu_id=n.candidate_id) AS direct_links;
-- 下列语句仅在 .54 完成且上述字段结构完全一致后运行。开放用户前应为零行。
SELECT COUNT(*) AS coefficient_count FROM product_pattern_size_ratio;
