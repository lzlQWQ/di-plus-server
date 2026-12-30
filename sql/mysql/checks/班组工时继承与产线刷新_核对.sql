-- V20261230.12。升级前在目标主库核对。只读取结构、计数和菜单操作，不返回业务资料或应用身份。
-- 两列、两个检查约束及一个唯一索引首次执行前都应不存在，升级后逐项存在。
SELECT table_name,column_name,column_type,is_nullable,column_default
FROM information_schema.columns
WHERE table_schema=DATABASE() AND ((table_name='personnel_capacity' AND column_name='inherit_hours')
    OR (table_name='supply_schedule_capacity' AND column_name='source_capacity_id'));
SELECT table_name,constraint_name,constraint_type
FROM information_schema.table_constraints
WHERE table_schema=DATABASE() AND ((table_name='personnel_capacity' AND constraint_name='chk_personnel_capacity_inherit_hours')
    OR (table_name='supply_schedule_capacity' AND constraint_name IN ('uk_schedule_capacity_source','chk_schedule_capacity_source')));
SELECT (SELECT COUNT(*) FROM personnel_capacity) AS team_days,
       (SELECT COUNT(*) FROM supply_schedule_capacity) AS line_days;

-- 升级前后两项查询入口各 1 个。首次执行前新操作、名称和排序均应无冲突。
SELECT p.menu_no,COUNT(*) AS query_entry
FROM menu p JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
WHERE p.menu_type=2 AND p.deleted=0 AND p.visible_flag=1 AND p.disabled_flag=0
  AND q.menu_type=3 AND q.perms_type=1 AND q.deleted=0 AND q.visible_flag=1 AND q.disabled_flag=0
  AND q.web_perms=q.api_perms
  AND ((p.menu_no='PERSONNEL_CAPACITY' AND q.api_perms='personnel:capacity:query'
       AND p.path='/business/personnel/capacity/list' AND p.component='/business/personnel/capacity/list.vue')
    OR (p.menu_no='SUPPLY_SCHEDULE' AND q.api_perms='supply:schedule:query'
       AND p.path='/business/supply/schedule/list' AND p.component='/business/supply/schedule/list.vue'))
GROUP BY p.menu_no;
SELECT p.menu_no,a.menu_name,a.sort,a.api_perms,a.web_perms,a.context_menu_id=p.id AS same_context,
       a.menu_type,a.perms_type,a.deleted,a.visible_flag,a.disabled_flag,
       (SELECT COUNT(*) FROM role_menu r WHERE r.menu_id=a.id) AS role_refs,
       (SELECT COUNT(*) FROM user_direct_permission u WHERE u.menu_id=a.id) AS user_refs
FROM menu a LEFT JOIN menu p ON a.parent_id=p.id
WHERE (p.menu_no='PERSONNEL_CAPACITY' AND (a.sort=4 OR a.menu_name='应用标准工时'))
   OR (p.menu_no='SUPPLY_SCHEDULE' AND (a.sort=56 OR a.menu_name='按班组刷新产线工时'))
   OR CONCAT_WS(',',a.web_perms,a.api_perms) REGEXP '(^|,)[[:space:]]*(personnel:capacity:applyStandards|supply:schedule:refreshTeam)[[:space:]]*(,|$)'
LIMIT 10;

-- 停写期间检查接下来两个菜单键的孤儿引用，首次部署前均应为 0。
SELECT (SELECT COUNT(*) FROM menu WHERE parent_id IN (m.next_id,m.next_id+1) OR context_menu_id IN (m.next_id,m.next_id+1)) AS child_refs,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id IN (m.next_id,m.next_id+1)) AS role_refs,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id IN (m.next_id,m.next_id+1)) AS user_refs
FROM (SELECT id+1 AS next_id FROM menu ORDER BY id DESC LIMIT 1) m;
SELECT COUNT(*) AS app_routes FROM open_endpoint WHERE route IN (
    'GET /admin/business/personnel/capacities/standards','GET /openapi/business/personnel/capacities/standards',
    'PUT /admin/business/personnel/capacities/standards','PUT /openapi/business/personnel/capacities/standards',
    'GET /admin/production/schedule/workloads/personnel','GET /openapi/production/schedule/workloads/personnel',
    'PUT /admin/production/schedule/workloads/personnel','PUT /openapi/production/schedule/workloads/personnel');

-- 以下仅在两项 ALTER 成功后执行。启用新版本前两个业务表行数不变，以下两项计数均为 0。
SELECT (SELECT COUNT(*) FROM personnel_capacity WHERE inherit_hours<>0) AS inherited_days,
       (SELECT COUNT(*) FROM supply_schedule_capacity WHERE source_capacity_id IS NOT NULL) AS bound_days;
