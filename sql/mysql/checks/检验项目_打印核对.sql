-- V20261229.195 升级前应仅有一条有效查询入口，位置、权限、下一主键引用、应用路由均应为 0。
SELECT COUNT(*) AS query_entry FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
WHERE p.menu_no='QUALITY_CRITERION' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
  AND p.path='/business/quality/criterion/list' AND p.component='/business/quality/criterion/list.vue'
  AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
  AND a.api_perms='quality:criterion:query' AND a.web_perms=a.api_perms;
SELECT COUNT(*) AS occupied FROM menu p JOIN menu a ON a.parent_id=p.id
WHERE p.menu_no='QUALITY_CRITERION' AND (a.sort=7 OR a.menu_name='打印预览');
SELECT COUNT(*) AS print_action FROM menu
WHERE CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*quality:criterion:print[[:space:]]*(,|$)';
SELECT (SELECT COUNT(*) FROM menu WHERE parent_id=m.last_id+1 OR context_menu_id=m.last_id+1) AS child_refs,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id=m.last_id+1) AS role_refs,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id=m.last_id+1) AS user_refs
FROM (SELECT MAX(id) AS last_id FROM menu) m;
SELECT COUNT(*) AS app_routes FROM open_endpoint WHERE route IN (
    'GET /admin/pageFields/qualityCriterion/print-preview','GET /openapi/pageFields/qualityCriterion/print-preview');
-- 升级后、单独授权前应为一行，角色和个人引用均为 0。升级前应为空。
SELECT a.id,p.menu_no,a.menu_name,a.sort,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id=a.id) AS role_refs,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id=a.id) AS user_refs
FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
WHERE p.menu_no='QUALITY_CRITERION' AND a.api_perms='quality:criterion:print' AND a.web_perms=a.api_perms
  AND a.menu_type=3 AND a.perms_type=1 AND a.sort=7 AND a.menu_name='打印预览'
  AND a.deleted=0 AND a.visible_flag=1 AND a.disabled_flag=0;
