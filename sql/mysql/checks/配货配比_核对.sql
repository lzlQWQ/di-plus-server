-- .47 前、.47 后和 .48 后均可单独执行 A、B 节。C 节仅在新表完整存在时执行。
-- A. .47 前核原表主键、版本、逻辑删除、明细归属和原数据摘要。新表必须不存在。
SELECT table_name,engine,table_collation FROM information_schema.tables
WHERE table_schema=DATABASE() AND table_name IN ('stock_document','stock_line','stock_allocation_ratio')
ORDER BY table_name;
SELECT table_name,column_name,column_type,is_nullable,column_default,extra,generation_expression FROM information_schema.columns
WHERE table_schema=DATABASE() AND (table_name='stock_allocation_ratio' OR
    (table_name IN ('stock_document','stock_line') AND column_name IN ('id','kind','status','document_id','quantity','version','deleted')))
ORDER BY table_name,ordinal_position;
SELECT 'stock_document' AS business_table,COUNT(*) AS rows_total,SUM(version) AS versions_total,SUM(deleted) AS deletions FROM stock_document
UNION ALL SELECT 'stock_line',COUNT(*),SUM(version),SUM(deleted) FROM stock_line;
-- .47 后新增 InnoDB 表 15 列、主键、三列单组唯一键、三项检查约束。无外键，不回写旧单。原表和数据摘要不变。
SELECT index_name,non_unique,seq_in_index,column_name FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name='stock_allocation_ratio' ORDER BY index_name,seq_in_index;
SELECT t.constraint_name,t.constraint_type,c.check_clause FROM information_schema.table_constraints t
LEFT JOIN information_schema.check_constraints c ON c.constraint_schema=t.constraint_schema AND c.constraint_name=t.constraint_name
WHERE t.table_schema=DATABASE() AND t.table_name='stock_allocation_ratio'
ORDER BY t.constraint_name;

-- B. 原页面及查询、按箱转出、打印预览唯一且不变，.48 后最大号只增二。
SELECT r.id AS root_id,p.id,p.menu_no,q.id AS query_action,e.id AS pack_action,a.id AS print_action,
       (SELECT MAX(id) FROM menu) AS last_menu
    FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE r.menu_no='FINISHED_OUT_ROOT' AND r.menu_type=1 AND r.disabled_flag=0 AND r.visible_flag=1 AND r.deleted=0
      AND p.menu_no='STOCK_ALLOCATE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/allocate/list' AND p.component='/business/stock/allocate/list.vue'
      AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
      AND q.api_perms='stock:allocate:query' AND q.web_perms=q.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.sort=51 AND e.api_perms='stock:allocate:pack' AND e.web_perms=e.api_perms
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.sort=53 AND a.api_perms='stock:allocate:print' AND a.web_perms=a.api_perms;
-- 冲突查重含已删除、禁用、同名和组合权限。执行前 0 行，之后仅当前页排序 54、55 两行。
SELECT x.id,x.parent_id,x.context_menu_id,x.menu_type,x.menu_no,x.menu_name,x.sort,x.path,x.component,
       x.api_perms,x.web_perms,x.deleted,x.disabled_flag,x.visible_flag,x.perms_type,x.create_by,x.update_by
FROM menu x
WHERE LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*stock:allocate:(ratio|ratiodispatch)[[:space:]]*(,|$)'
   OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*stock:allocate:(ratio|ratiodispatch)[[:space:]]*(,|$)'
   OR ((x.parent_id IN (SELECT id FROM menu WHERE menu_no='STOCK_ALLOCATE')
     OR x.context_menu_id IN (SELECT id FROM menu WHERE menu_no='STOCK_ALLOCATE'))
     AND (x.sort IN (54,55) OR x.menu_name IN ('编辑配货配比','按配比转出')))
ORDER BY x.id LIMIT 20;
-- 不得继承悬空绑定。首次正式授权前，两项均须为 0。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE api_perms='stock:allocate:ratio'),COALESCE(MAX(id),0)+1) AS first_id FROM menu
)
SELECT (SELECT COUNT(*) FROM role_menu m JOIN reserved n ON m.menu_id BETWEEN n.first_id AND n.first_id+1) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved n ON u.menu_id BETWEEN n.first_id AND n.first_id+1) AS direct_links;

-- C. 仅 .47 后执行。开放业务前结果为零，不从任何旧单推算分组。
SELECT COUNT(*) AS ratio_rows FROM stock_allocation_ratio;
