-- 只读。.30 后核对四表及两份初始布局。上一步的菜单冲突应仍为空，第三、四项 .31 后才有结果。
SELECT table_name,COUNT(*) columns_per_table FROM information_schema.columns WHERE table_schema=DATABASE()
 AND table_name IN ('annual_plan','annual_quota','annual_allocation','annual_assignment') GROUP BY table_name;
SELECT resource_code,COUNT(*) layout_rows FROM support_page_design
 WHERE resource_code IN ('annualPlan','annualAllocation') GROUP BY resource_code;
-- 预期年度企划 14 操作，企划分配 15 操作，操作权限和页面一致且分别唯一。
SELECT p.menu_no,p.sort,p.path,COUNT(a.id) actions,COUNT(DISTINCT a.api_perms) permissions
 FROM menu p JOIN menu r ON p.parent_id=r.id
 LEFT JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id AND a.menu_type=3
   AND a.api_perms=a.web_perms AND a.perms_type=1 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1
 WHERE p.menu_no IN ('ANNUAL_PLAN','ANNUAL_ALLOCATION') AND r.menu_no='DEVELOPMENT_ROOT'
   AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
 GROUP BY p.menu_no,p.sort,p.path;
-- 预期 29 个操作，按资源和动作逐一复核。仅查询功能权限，不读账号数据。
SELECT api_perms,web_perms,COUNT(*) key_count FROM menu
 WHERE api_perms LIKE 'annual:%' OR api_perms LIKE 'design:annual%'
 GROUP BY api_perms,web_perms ORDER BY api_perms;
