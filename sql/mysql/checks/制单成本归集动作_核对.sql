-- 升级前后只读。核实目标库及严格模式，根目录、页面、已有查询、历史、制单结案归集动作仅一组。
SELECT DATABASE() AS db_name,@@session.sql_mode AS session_mode;
SELECT r.id AS root_id,p.id AS page_id,q.id AS query_id,h.id AS history_id,c.id AS collect_id,
       (SELECT COALESCE(MAX(id),0) FROM menu) AS last_menu
    FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    JOIN menu h ON h.parent_id=p.id AND h.context_menu_id=p.id
    JOIN menu c ON c.parent_id=p.id AND c.context_menu_id=p.id
    WHERE r.menu_no='FINANCE_COST_ROOT' AND r.menu_type=1 AND r.disabled_flag=0 AND r.visible_flag=1 AND r.deleted=0
      AND p.menu_no='MPS_COST' AND p.menu_type=2 AND p.sort=10 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cost/list' AND p.component='/business/cost/list.vue'
      AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
      AND q.sort=1 AND q.api_perms='mps:cost:query' AND q.web_perms=q.api_perms
      AND h.menu_type=3 AND h.deleted=0 AND h.disabled_flag=0 AND h.visible_flag=1 AND h.perms_type=1
      AND h.sort=4 AND h.api_perms='mps:cost:history' AND h.web_perms=h.api_perms
      AND c.menu_type=3 AND c.deleted=0 AND c.disabled_flag=0 AND c.visible_flag=1 AND c.perms_type=1
      AND c.sort=20 AND c.api_perms='mps:cost:collect' AND c.web_perms=c.api_perms;
-- 无冲突才可升级。之后仅新增 4 行，动作排序 21 至 24。包括停用和逻辑删除的冲突。
SELECT id,parent_id,context_menu_id,sort,menu_type,menu_name,api_perms,web_perms,
       deleted,disabled_flag,visible_flag,perms_type,create_by,update_by
FROM menu
WHERE LOWER(api_perms) REGEXP '(^|,)[[:space:]]*mps:cost:(allocation|aggregate|close|reopen)[[:space:]]*(,|$)'
 OR LOWER(web_perms) REGEXP '(^|,)[[:space:]]*mps:cost:(allocation|aggregate|close|reopen)[[:space:]]*(,|$)'
 OR ((parent_id IN (SELECT id FROM menu WHERE menu_no='MPS_COST')
   OR context_menu_id IN (SELECT id FROM menu WHERE menu_no='MPS_COST'))
   AND (sort BETWEEN 21 AND 24 OR menu_name IN ('查看分摊归集','采集分摊费用','核算结案','核算解结')))
ORDER BY id LIMIT 20;
-- 正式授权前所有计数须为 0，不得承接悬空项。角色、个人、应用和布局须另以原始清单逐项比较。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE api_perms='mps:cost:allocation'),COALESCE(MAX(id),0)+1) AS first_id FROM menu
)
SELECT (SELECT COUNT(*) FROM role_menu m JOIN reserved n ON m.menu_id BETWEEN n.first_id AND n.first_id+3) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved n ON u.menu_id BETWEEN n.first_id AND n.first_id+3) AS user_links,
       (SELECT COUNT(*) FROM role_field_permission WHERE resource_code='mpsCostClosure') AS role_fields,
       (SELECT COUNT(*) FROM user_direct_permission WHERE resource_code='mpsCostClosure') AS user_fields,
       (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP '/(openapi|admin)/mps/cost/([^/]+/)?(allocations|closures|reopenings)$') AS open_links;
