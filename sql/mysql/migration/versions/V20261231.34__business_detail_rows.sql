-- 适用版本 .33。先执行业务明细列管理_核对.sql，保持菜单、授权和业务停写，按原菜单最大主键预留连续五个编号。
-- 同一连接单事务。父级不唯一、按钮位置占用或权限冲突均须停止并回滚，不允许忽略错误继续。
-- 不改原菜单，不授角色、个人或开放应用，不改字段、数据范围、布局和业务数据。
START TRANSACTION;
SET @material_process = (
    SELECT p.id FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    WHERE r.menu_no='MATERIAL_FABRIC_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='MATERIAL_PROCESS' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/material/process/list' AND p.component='/business/material/process/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:process:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.api_perms='design:materialProcess:edit' AND e.web_perms=e.api_perms
      AND NOT EXISTS (
        SELECT 1 FROM menu x
        WHERE ((x.parent_id=p.id OR x.context_menu_id=p.id) AND (x.sort=205 OR x.menu_name='明细列管理'))
          OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)'
          OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)'
      )
    FOR UPDATE
);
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
      AND e.api_perms='design:workstationPlan:edit' AND e.web_perms=e.api_perms
      AND NOT EXISTS (
        SELECT 1 FROM menu x
        WHERE ((x.parent_id=p.id OR x.context_menu_id=p.id) AND (x.sort=205 OR x.menu_name='明细列管理'))
          OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)'
          OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)'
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
      AND e.api_perms='design:annualPlan:edit' AND e.web_perms=e.api_perms
      AND NOT EXISTS (
        SELECT 1 FROM menu x
        WHERE ((x.parent_id=p.id OR x.context_menu_id=p.id) AND (x.sort=205 OR x.menu_name='明细列管理'))
          OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)'
          OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)'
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
      AND e.api_perms='design:annualAllocation:edit' AND e.web_perms=e.api_perms
      AND NOT EXISTS (
        SELECT 1 FROM menu x
        WHERE ((x.parent_id=p.id OR x.context_menu_id=p.id) AND (x.sort=205 OR x.menu_name='明细列管理'))
          OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)'
          OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)'
      )
    FOR UPDATE
);
SET @material_pricing = (
    SELECT p.id FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    WHERE r.menu_no='MATERIAL_ROOT' AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
      AND p.menu_no='MATERIAL_PRICING' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/material/pricing/list' AND p.component='/business/material/pricing/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='material:pricing:query' AND a.web_perms=a.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.api_perms='design:materialPricing:edit' AND e.web_perms=e.api_perms
      AND NOT EXISTS (
        SELECT 1 FROM menu x
        WHERE ((x.parent_id=p.id OR x.context_menu_id=p.id) AND (x.sort=205 OR x.menu_name='明细列管理'))
          OR LOWER(x.api_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)'
          OR LOWER(x.web_perms) REGEXP '(^|,)[[:space:]]*(design:materialprocess:rows|design:workstationplan:rows|design:annualplan:rows|design:annualallocation:rows|design:materialpricing:rows)[[:space:]]*(,|$)'
      )
    FOR UPDATE
);
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@material_process,205,'design:materialProcess:rows','design:materialProcess:rows',@material_process,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@station_plan,205,'design:workstationPlan:rows','design:workstationPlan:rows',@station_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@annual_plan,205,'design:annualPlan:rows','design:annualPlan:rows',@annual_plan,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@annual_allocation,205,'design:annualAllocation:rows','design:annualAllocation:rows',@annual_allocation,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','明细列管理',3,@material_pricing,205,'design:materialPricing:rows','design:materialPricing:rows',@material_pricing,1,1,1);
COMMIT;
