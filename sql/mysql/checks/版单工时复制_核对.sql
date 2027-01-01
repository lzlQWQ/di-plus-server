-- .51 升级前后均只读。先留存 .50 的结构、授权、菜单快照。严格模式启用，根目录到页面只返回一组。
SELECT DATABASE() AS db_name, @@session.sql_mode AS session_mode;
SELECT r.id AS root_id,p.id AS page_id,q.id AS query_id,e.id AS update_id,c.id AS copy_id,a.id AS last_node_id,
       (SELECT COALESCE(MAX(id),0) FROM menu) AS last_menu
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
      AND c.sort=4 AND c.api_perms='product:pattern:copy' AND c.web_perms=c.api_perms
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.sort=14 AND a.api_perms='product:pattern:unapproveNode' AND a.web_perms=a.api_perms;
-- 原动作列须为非空 JSON，版本为非空整数，动态值行键、业务资源和主记录字段均应存在。
SELECT TABLE_NAME,COLUMN_NAME,DATA_TYPE,IS_NULLABLE FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA=DATABASE() AND ((TABLE_NAME='product_pattern' AND COLUMN_NAME IN ('actions','version'))
   OR (TABLE_NAME='support_page_value' AND COLUMN_NAME IN ('record_id','resource_code','row_id')))
ORDER BY TABLE_NAME,COLUMN_NAME;
-- 升级前必须为 0 行，之后仅新增一个启用动作。包含禁用、删除、同名、组合权限或上下文排序冲突。
SELECT x.id,x.menu_type,x.parent_id,x.context_menu_id,x.menu_no,x.menu_name,x.sort,x.api_perms,x.web_perms,
       x.deleted,x.disabled_flag,x.visible_flag,x.perms_type,x.create_by,x.update_by
FROM menu x
WHERE LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*product:pattern:copyie[[:space:]]*(,|$)'
   OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*product:pattern:copyie[[:space:]]*(,|$)'
   OR ((x.parent_id IN (SELECT id FROM menu WHERE menu_no='PRODUCT_PATTERN')
     OR x.context_menu_id IN (SELECT id FROM menu WHERE menu_no='PRODUCT_PATTERN'))
     AND (x.sort=15 OR x.menu_name='复制版单工时'))
ORDER BY x.id LIMIT 20;
-- 不得继承任何悬空授权。首次分配权限前两个计数均为 0。另对照应用与权限快照，核对无路由授权。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE api_perms='product:pattern:copyIe'),COALESCE(MAX(id),0)+1) AS candidate_id FROM menu
)
SELECT (SELECT COUNT(*) FROM role_menu m JOIN reserved n ON m.menu_id=n.candidate_id) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved n ON u.menu_id=n.candidate_id) AS direct_links;
