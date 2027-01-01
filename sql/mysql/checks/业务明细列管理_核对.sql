-- 只读核验。前后均为五个不同的原页面，各有唯一可用的原查询、编辑页面操作。记录升级前菜单最大号。
SELECT p.id,p.menu_no,a.id AS query_action,e.id AS edit_action,(SELECT MAX(id) FROM menu) AS last_menu
    FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    WHERE (r.menu_no='MATERIAL_FABRIC_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='MATERIAL_PROCESS' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/material/process/list' AND p.component='/business/material/process/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:process:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.api_perms='design:materialProcess:edit' AND e.web_perms=e.api_perms)
       OR (r.menu_no='SUPPLY_BOM_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='WORKSTATION_PLAN' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/workstation/plan/list' AND p.component='/business/workstation/plan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='workstation:plan:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.api_perms='design:workstationPlan:edit' AND e.web_perms=e.api_perms)
       OR (r.menu_no='DEVELOPMENT_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='ANNUAL_PLAN' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/annual/plan/list' AND p.component='/business/annual/plan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='annual:plan:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.api_perms='design:annualPlan:edit' AND e.web_perms=e.api_perms)
       OR (r.menu_no='DEVELOPMENT_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='ANNUAL_ALLOCATION' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/annual/allocation/list' AND p.component='/business/annual/allocation/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='annual:allocation:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.api_perms='design:annualAllocation:edit' AND e.web_perms=e.api_perms)
       OR (r.menu_no='MATERIAL_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='MATERIAL_PRICING' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/material/pricing/list' AND p.component='/business/material/pricing/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:pricing:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.api_perms='design:materialPricing:edit' AND e.web_perms=e.api_perms)
ORDER BY FIELD(p.menu_no,'MATERIAL_PROCESS','WORKSTATION_PLAN','ANNUAL_PLAN','ANNUAL_ALLOCATION','MATERIAL_PRICING');

-- 覆盖失效、逻辑删除、上下文异常、同位置占用和混合权限。升级前零行，升级后按新增主键仅五行。
SELECT x.id,x.parent_id,x.context_menu_id,x.menu_type,x.menu_no,x.menu_name,x.sort,x.path,x.component,x.api_perms,x.web_perms,
       x.deleted,x.disabled_flag,x.visible_flag,x.perms_type,x.create_by,x.update_by
FROM menu x
WHERE (LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)'
          OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)')
   OR ((x.parent_id IN (SELECT id FROM menu WHERE menu_no IN ('MATERIAL_PROCESS','WORKSTATION_PLAN','ANNUAL_PLAN','ANNUAL_ALLOCATION','MATERIAL_PRICING'))
     OR x.context_menu_id IN (SELECT id FROM menu WHERE menu_no IN ('MATERIAL_PROCESS','WORKSTATION_PLAN','ANNUAL_PLAN','ANNUAL_ALLOCATION','MATERIAL_PRICING'))) AND (x.sort=205 OR x.menu_name='明细列管理'))
ORDER BY x.id;

-- 首次升级前记录原最大号加一，之后依次核对五个新增号。执行后首次授权前两项均为零。
WITH reserved AS (
    SELECT COALESCE((SELECT MIN(id) FROM menu WHERE api_perms='design:materialProcess:rows'), COALESCE(MAX(id),0)+1) AS start_id FROM menu
)
SELECT (SELECT COUNT(*) FROM role_menu m JOIN reserved n ON m.menu_id BETWEEN n.start_id AND n.start_id+4) AS role_links,
       (SELECT COUNT(*) FROM user_direct_permission u JOIN reserved n ON u.menu_id BETWEEN n.start_id AND n.start_id+4) AS direct_links;
