-- 仅在 .34 已完成且三页明细列管理动作均有效时执行。先按企划与工位明细导入_核对.sql 核实原授权及连续三个编号。
-- 停止业务、菜单和授权写入，同一连接单事务执行。发现父级缺失、重复、排序或权限冲突立即停止并回滚。
-- 不改其他操作，不授角色、个人或应用权限，不写布局、字段值、业务数据和原有授权。
START TRANSACTION;
SET @station_plan = (
    SELECT p.id FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    WHERE r.menu_no='SUPPLY_BOM_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='WORKSTATION_PLAN' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/workstation/plan/list' AND p.component='/business/workstation/plan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='workstation:plan:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.sort=205 AND e.api_perms='design:workstationPlan:rows' AND e.web_perms=e.api_perms
      AND NOT EXISTS (
        SELECT 1 FROM menu x
        WHERE ((x.parent_id=p.id OR x.context_menu_id=p.id) AND (x.sort=11 OR x.menu_name='导入明细动态字段'))
          OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(workstation:plan:import|annual:plan:import|annual:allocation:import)[[:space:]]*(,|$)'
          OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(workstation:plan:import|annual:plan:import|annual:allocation:import)[[:space:]]*(,|$)'
      )
    FOR UPDATE
);
SET @annual_plan = (
    SELECT p.id FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    WHERE r.menu_no='DEVELOPMENT_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='ANNUAL_PLAN' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/annual/plan/list' AND p.component='/business/annual/plan/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='annual:plan:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.sort=205 AND e.api_perms='design:annualPlan:rows' AND e.web_perms=e.api_perms
      AND NOT EXISTS (
        SELECT 1 FROM menu x
        WHERE ((x.parent_id=p.id OR x.context_menu_id=p.id) AND (x.sort=8 OR x.menu_name='导入明细动态字段'))
          OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(workstation:plan:import|annual:plan:import|annual:allocation:import)[[:space:]]*(,|$)'
          OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(workstation:plan:import|annual:plan:import|annual:allocation:import)[[:space:]]*(,|$)'
      )
    FOR UPDATE
);
SET @annual_allocation = (
    SELECT p.id FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    WHERE r.menu_no='DEVELOPMENT_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='ANNUAL_ALLOCATION' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/annual/allocation/list' AND p.component='/business/annual/allocation/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='annual:allocation:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.sort=205 AND e.api_perms='design:annualAllocation:rows' AND e.web_perms=e.api_perms
      AND NOT EXISTS (
        SELECT 1 FROM menu x
        WHERE ((x.parent_id=p.id OR x.context_menu_id=p.id) AND (x.sort=9 OR x.menu_name='导入明细动态字段'))
          OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(workstation:plan:import|annual:plan:import|annual:allocation:import)[[:space:]]*(,|$)'
          OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(workstation:plan:import|annual:plan:import|annual:allocation:import)[[:space:]]*(,|$)'
      )
    FOR UPDATE
);
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入明细动态字段',3,@station_plan,11,'workstation:plan:import','workstation:plan:import',@station_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入明细动态字段',3,@annual_plan,8,'annual:plan:import','annual:plan:import',@annual_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入明细动态字段',3,@annual_allocation,9,'annual:allocation:import','annual:allocation:import',@annual_allocation,1,1,1);
COMMIT;
