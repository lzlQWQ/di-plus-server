-- 只读。先核验 .29 主线和菜单树版本，安排结构与权限变更窗口。
-- 第 1 至 3 项应为空。最后一项应只有在用研发父级下设计师任务及其唯一同源查询权限。
SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE()
  AND table_name IN ('annual_plan','annual_quota','annual_allocation','annual_assignment');
SELECT resource_code FROM support_page_design WHERE resource_code IN ('annualPlan','annualAllocation');
SELECT menu_no,menu_type,sort,path,api_perms FROM menu WHERE menu_no IN ('ANNUAL_PLAN','ANNUAL_ALLOCATION')
   OR path LIKE '/business/annual/%' OR component LIKE '/business/annual/%'
   OR api_perms LIKE 'annual:%' OR api_perms LIKE 'design:annual%'
   OR web_perms LIKE 'annual:%' OR web_perms LIKE 'design:annual%'
   OR (parent_id IN (SELECT id FROM menu WHERE menu_no='DEVELOPMENT_ROOT' AND deleted=0) AND sort IN (12,14));
SELECT COUNT(*) AS eligible_anchors
    FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE r.menu_no='DEVELOPMENT_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='DESIGN_TASK' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/project/design/list' AND p.component='/business/project/design/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='project:design:query' AND a.web_perms=a.api_perms;
