-- .37 前后各查一次。全程保持停写，不根据历史最大号猜测本库编号。
-- 第一项前后均唯一，原根、报价页、查询、编辑和按工序重算工费操作不变，最大菜单号只增加一。
SELECT r.id AS root_id,p.id,p.menu_no,q.id AS query_action,e.id AS update_action,a.id AS labor_action,
       (SELECT MAX(id) FROM menu) AS last_menu
    FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE r.menu_no='DEVELOPMENT_ROOT' AND r.menu_type=1 AND r.disabled_flag=0 AND r.visible_flag=1 AND r.deleted=0
      AND p.menu_no='SAMPLE_QUOTE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/quote/list' AND p.component='/business/sample/quote/list.vue'
      AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
      AND q.api_perms='sample:quote:query' AND q.web_perms=q.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.api_perms='sample:quote:update' AND e.web_perms=e.api_perms
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.sort=57 AND a.api_perms='sample:quote:applyLabor' AND a.web_perms=a.api_perms;

-- 第二项含停用、删除、同名、同位置与组合权限。操作前空，操作后唯一且等于前一最大菜单号加一。
SELECT x.id,x.parent_id,x.context_menu_id,x.menu_type,x.menu_no,x.menu_name,x.sort,x.path,x.component,
       x.api_perms,x.web_perms,x.deleted,x.disabled_flag,x.visible_flag,x.perms_type,x.create_by,x.update_by
FROM menu x
WHERE LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*sample:quote:refreshproduction[[:space:]]*(,|$)'
   OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*sample:quote:refreshproduction[[:space:]]*(,|$)'
   OR ((x.parent_id IN (SELECT id FROM menu WHERE menu_no='SAMPLE_QUOTE')
     OR x.context_menu_id IN (SELECT id FROM menu WHERE menu_no='SAMPLE_QUOTE'))
     AND (x.sort=58 OR x.menu_name='按生产单刷新用料'))
ORDER BY x.id LIMIT 20;

-- 第三项前后均为零。不得沿用孤立角色授权或个人授权。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE api_perms='sample:quote:refreshProduction'), COALESCE(MAX(id),0)+1) AS start_id FROM menu
)
SELECT (SELECT COUNT(*) FROM role_menu m JOIN reserved n ON m.menu_id=n.start_id) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved n ON u.menu_id=n.start_id) AS direct_links;

-- 第四项校验报价业务未被本菜单增量改写。只返回合计。
SELECT COUNT(*) AS quote_count, SUM(version) AS version_sum, SUM(deleted) AS deleted_count
FROM sample_document WHERE kind='quote';
