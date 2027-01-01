-- 保持业务和授权停写。前后均为三行，记录原最大菜单号，每页须有唯一查询及 .34 明细列管理入口。
SELECT p.id,p.menu_no,a.id AS query_action,e.id AS rows_action,(SELECT MAX(id) FROM menu) AS last_menu
    FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    WHERE (r.menu_no='SUPPLY_BOM_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='WORKSTATION_PLAN' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/workstation/plan/list' AND p.component='/business/workstation/plan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='workstation:plan:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.sort=205 AND e.api_perms='design:workstationPlan:rows' AND e.web_perms=e.api_perms)
       OR (r.menu_no='DEVELOPMENT_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='ANNUAL_PLAN' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/annual/plan/list' AND p.component='/business/annual/plan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='annual:plan:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.sort=205 AND e.api_perms='design:annualPlan:rows' AND e.web_perms=e.api_perms)
       OR (r.menu_no='DEVELOPMENT_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='ANNUAL_ALLOCATION' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/annual/allocation/list' AND p.component='/business/annual/allocation/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='annual:allocation:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.sort=205 AND e.api_perms='design:annualAllocation:rows' AND e.web_perms=e.api_perms)
ORDER BY FIELD(p.menu_no,'WORKSTATION_PLAN','ANNUAL_PLAN','ANNUAL_ALLOCATION');

-- 升级前无行。升级后按编号依次为工位方案、年度企划、企划分配，排序分别为 11、8、9。
SELECT x.id,x.parent_id,x.context_menu_id,x.menu_type,x.menu_no,x.menu_name,x.sort,x.path,x.component,x.api_perms,x.web_perms,
       x.deleted,x.disabled_flag,x.visible_flag,x.perms_type,x.create_by,x.update_by
FROM menu x
WHERE (LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(workstation:plan:import|annual:plan:import|annual:allocation:import)[[:space:]]*(,|$)'
          OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(workstation:plan:import|annual:plan:import|annual:allocation:import)[[:space:]]*(,|$)')
   OR ((x.parent_id IN (SELECT id FROM menu WHERE menu_no='WORKSTATION_PLAN')
     OR x.context_menu_id IN (SELECT id FROM menu WHERE menu_no='WORKSTATION_PLAN')) AND (x.sort=11 OR x.menu_name='导入明细动态字段'))
   OR ((x.parent_id IN (SELECT id FROM menu WHERE menu_no='ANNUAL_PLAN')
     OR x.context_menu_id IN (SELECT id FROM menu WHERE menu_no='ANNUAL_PLAN')) AND (x.sort=8 OR x.menu_name='导入明细动态字段'))
   OR ((x.parent_id IN (SELECT id FROM menu WHERE menu_no='ANNUAL_ALLOCATION')
     OR x.context_menu_id IN (SELECT id FROM menu WHERE menu_no='ANNUAL_ALLOCATION')) AND (x.sort=9 OR x.menu_name='导入明细动态字段'))
ORDER BY x.id;

-- 首次升级前后，直至经独立审核的授权前，均不允许存在目标菜单的角色或个人授权。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE api_perms='workstation:plan:import'), COALESCE(MAX(id),0)+1) AS start_id FROM menu
)
SELECT (SELECT COUNT(*) FROM role_menu m JOIN reserved n ON m.menu_id BETWEEN n.start_id AND n.start_id+2) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved n ON u.menu_id BETWEEN n.start_id AND n.start_id+2) AS direct_links;
