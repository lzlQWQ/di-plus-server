-- V20261230.13 升级前 query_entry=1，首次安装其他计数为 0。只看数量与菜单主键，不查询应用、员工或财务资料。
SELECT COUNT(*) AS query_entry FROM menu p JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
WHERE p.menu_no='FINANCE_TRADE_FEE' AND p.menu_type=2 AND p.deleted=0 AND p.visible_flag=1 AND p.disabled_flag=0
  AND p.path='/business/finance/tradefee/list' AND p.component='/business/finance/tradefee/list.vue'
  AND q.menu_type=3 AND q.perms_type=1 AND q.deleted=0 AND q.visible_flag=1 AND q.disabled_flag=0
  AND q.api_perms='finance:tradefee:query' AND q.web_perms=q.api_perms;
SELECT COUNT(*) AS occupied FROM menu p JOIN menu a ON a.parent_id=p.id
WHERE p.menu_no='FINANCE_TRADE_FEE' AND (a.sort=20 OR a.menu_name='打印预览');
SELECT COUNT(*) AS print_action FROM menu
WHERE CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*finance:tradefee:print[[:space:]]*(,|$)';
SELECT (SELECT COUNT(*) FROM menu WHERE parent_id=m.next_id OR context_menu_id=m.next_id) AS child_refs,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id=m.next_id) AS role_refs,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id=m.next_id) AS user_refs
FROM (SELECT id+1 AS next_id FROM menu ORDER BY id DESC LIMIT 1) m;
SELECT COUNT(*) AS app_routes FROM open_endpoint WHERE route IN (
    'GET /admin/pageFields/financeTradeFee/print-preview','GET /openapi/pageFields/financeTradeFee/print-preview');
-- 菜单升级后 occupied=1、print_action=1，下列查询一行。独立授权前 role_refs、user_refs 均为 0。
SELECT a.id,p.menu_no,a.menu_name,a.sort,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id=a.id) AS role_refs,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id=a.id) AS user_refs
FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
WHERE p.menu_no='FINANCE_TRADE_FEE' AND p.menu_type=2 AND p.deleted=0
  AND a.api_perms='finance:tradefee:print' AND a.web_perms=a.api_perms
  AND a.menu_type=3 AND a.perms_type=1 AND a.sort=20 AND a.menu_name='打印预览'
  AND a.deleted=0 AND a.visible_flag=1 AND a.disabled_flag=0;
