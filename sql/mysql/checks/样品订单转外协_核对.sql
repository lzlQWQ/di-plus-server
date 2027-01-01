-- .42 前、第一条 ALTER 后、第二条 ALTER 后和 .43 后按需只读执行，在同一维护窗口比较。
-- A. 原表及依赖列必须齐全，均为 InnoDB。保留原排序规则、索引和外键，先核对原结构和备份。
SELECT table_name,engine,table_collation FROM information_schema.tables
WHERE table_schema=DATABASE() AND table_name IN ('sample_document','sample_line','cooperation_document','cooperation_line')
ORDER BY table_name;
SELECT table_name,column_name,column_type,is_nullable,extra,generation_expression FROM information_schema.columns
WHERE table_schema=DATABASE() AND table_name IN ('sample_document','sample_line','cooperation_document','cooperation_line')
  AND column_name IN ('id','kind','status','deleted','document_id','version','production_id','production_line_id',
                      'sample_order_id','sample_order_version','active_sample_order_id','sample_line_id','sample_line_version')
ORDER BY table_name,column_name;
-- B. 增量前新列和 uk_coop_active_sample 均不存在。第一条后仅单头新增三列和单列唯一键，第二条后再有明细两列。
-- 两个业务主键列为无符号 bigint，版本为无符号 int，均可空。生成列为无符号 bigint 且 STORED GENERATED。
-- 索引 non_unique=0，字段为 active_sample_order_id，其他索引不变。无新增外键，保留历史关系。
SELECT table_name,index_name,non_unique,seq_in_index,column_name FROM information_schema.statistics
WHERE table_schema=DATABASE() AND table_name IN ('cooperation_document','cooperation_line')
ORDER BY table_name,index_name,seq_in_index;
SELECT table_name,constraint_name,column_name,referenced_table_name,referenced_column_name
FROM information_schema.key_column_usage
WHERE table_schema=DATABASE() AND table_name IN ('cooperation_document','cooperation_line') AND referenced_table_name IS NOT NULL
ORDER BY table_name,constraint_name,ordinal_position;
-- C. 仅比较摘要，增量不写原业务数据，四项前后完全一致。遇结构或摘要异常应暂停，禁止重新执行已成功的 ALTER。
SELECT 'sample_document' AS business_table,COUNT(*) AS rows_total, SUM(version) AS versions_total,SUM(deleted) AS deletions FROM sample_document
UNION ALL SELECT 'sample_line',COUNT(*),SUM(version),SUM(deleted) FROM sample_line
UNION ALL SELECT 'cooperation_document',COUNT(*),SUM(version),SUM(deleted) FROM cooperation_document
UNION ALL SELECT 'cooperation_line',COUNT(*),SUM(version),SUM(deleted) FROM cooperation_line;

-- .43 前后各查一次。全程保持停写，不根据历史最大号猜测本库编号。
-- 第一项前后均唯一，原根、样品订单页、查询、转生产单和样衣冲销操作不变，最大菜单号只增加一。
SELECT r.id AS root_id,p.id,p.menu_no,q.id AS query_action,e.id AS production_action,a.id AS reverse_action,
       (SELECT MAX(id) FROM menu) AS last_menu
    FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE r.menu_no='SAMPLE_ROOT' AND r.menu_type=1 AND r.disabled_flag=0 AND r.visible_flag=1 AND r.deleted=0
      AND p.menu_no='SAMPLE_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/order/list' AND p.component='/business/sample/order/list.vue'
      AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
      AND q.api_perms='sample:order:query' AND q.web_perms=q.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.api_perms='sample:order:transferProduction' AND e.web_perms=e.api_perms
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.sort=59 AND a.api_perms='sample:order:stockReverse' AND a.web_perms=a.api_perms;

-- 第二项含停用、删除、同名、同位置与组合权限。操作前空，操作后唯一且等于前一最大菜单号加一。
SELECT x.id,x.parent_id,x.context_menu_id,x.menu_type,x.menu_no,x.menu_name,x.sort,x.path,x.component,
       x.api_perms,x.web_perms,x.deleted,x.disabled_flag,x.visible_flag,x.perms_type,x.create_by,x.update_by
FROM menu x
WHERE LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*sample:order:transferprocess[[:space:]]*(,|$)'
   OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*sample:order:transferprocess[[:space:]]*(,|$)'
   OR ((x.parent_id IN (SELECT id FROM menu WHERE menu_no='SAMPLE_ORDER')
     OR x.context_menu_id IN (SELECT id FROM menu WHERE menu_no='SAMPLE_ORDER'))
     AND (x.sort=60 OR x.menu_name='按样单建外协单'))
ORDER BY x.id LIMIT 20;

-- 第三项前后均为零。不得沿用孤立角色授权或个人授权。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE api_perms='sample:order:transferProcess'), COALESCE(MAX(id),0)+1) AS start_id FROM menu
)
SELECT (SELECT COUNT(*) FROM role_menu m JOIN reserved n ON m.menu_id=n.start_id) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved n ON u.menu_id=n.start_id) AS direct_links;

-- D. 以下两项按阶段单独执行。第一条 ALTER 完成后仅查第一项，第二条完成后可同时查询。
-- 在首次业务开放之前两个结果均应为零，禁止旧单按单号或款名回填。
SELECT COUNT(*) AS populated_heads FROM cooperation_document
WHERE sample_order_id IS NOT NULL OR sample_order_version IS NOT NULL OR active_sample_order_id IS NOT NULL;
SELECT COUNT(*) AS populated_lines FROM cooperation_line
WHERE sample_line_id IS NOT NULL OR sample_line_version IS NOT NULL;
