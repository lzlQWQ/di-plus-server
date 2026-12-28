-- V20261228.60 依赖 .59，沿用 .49 的数据中心和既有生产排产。新增 2 个目录、3 个页面、17 个操作点。
-- 停写备份后先执行 checks/订单进度与制单成本_菜单核对.sql。严格模式，同一连接执行，遇错立即停止并回滚。
-- 不重排原菜单，不授予角色、个人、应用任何权限，不修改来源页面设计。
START TRANSACTION;
SET @data_center_root = (SELECT id FROM menu WHERE menu_no='DATA_CENTER_ROOT' AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0);
SET @supply_settlement_root = (SELECT id FROM menu WHERE menu_no='SUPPLY_SETTLEMENT_ROOT' AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0);
SET @supply_schedule = (
    SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_SCHEDULE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/schedule/list' AND p.component='/business/supply/schedule/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:schedule:export' AND a.web_perms=a.api_perms
);

-- 前置不完整或有冲突时不发放主键，首条插入因空主键失败，禁止跳过。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id),0) AS last_id,
            COUNT(CASE WHEN menu_no IN ('DATA_ORDER_REPORT_ROOT','DATA_FINANCE_REPORT_ROOT','ORDER_TRACK','FINANCE_LEDGER','MPS_COST')
          OR path REGEXP '^/business/(track|finance/ledger|cost)(/|$)'
          OR component REGEXP '^/business/(track|finance/ledger|cost)(/|$)'
          OR CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
              '(^|,)[[:space:]]*((order:track|finance:ledger|mps:cost):|',
              'supply:schedule:(split|shift|lock|unlock|capacityQuery|capacityAdd|capacityUpdate|exportPlan)[[:space:]]*(,|$))') THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0
      AND @data_center_root IS NOT NULL AND @supply_settlement_root IS NOT NULL AND @supply_schedule IS NOT NULL
      AND (SELECT COUNT(DISTINCT resource_code) FROM support_page_design WHERE resource_code IN ('productionOrder','mpsOrder','supplySchedule'))=3
      AND (SELECT COUNT(*) FROM menu WHERE menu_type IN (1,2) AND deleted=0 AND (
             (parent_id=@data_center_root AND (sort=5 OR menu_name='订单报表'))
          OR (parent_id=@data_center_root AND (sort=20 OR menu_name='财务报表'))
          OR (parent_id=@supply_settlement_root AND (sort=15 OR menu_name='制单成本核算'))))=0
      AND (SELECT COUNT(*) FROM menu WHERE parent_id=@supply_schedule AND deleted=0 AND (sort IN (8,9,10,11,12,13,14,15)
           OR menu_name IN ('拆分排期','顺延','锁排','解锁','查询产能','新增产能','修改产能','导出排期')))=0
      AND (SELECT COUNT(*) FROM menu WHERE parent_id BETWEEN m.last_id+1 AND m.last_id+22 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+22)=0
      AND (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+22)=0
      AND (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND (resource_code IN ('orderTrack','orderTrackMaterial','financeLedger','mpsCost','mpsCostLine')
          OR (resource_code='supplySchedule' AND field_code IN ('scheduleLocked','occupied','available'))
          OR (resource_code REGEXP '^(supply(Issue|Extra|Refund)|cooperationProcess)(Create)?$' AND field_code='mpsId')
          OR (resource_code REGEXP '^(supply(Schedule|Progress|Outsource|Accept)(Create)?|stock[A-Za-z]+)$' AND field_code='mpsLineId')))=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+22 OR (deleted=0 AND (resource_code IN ('orderTrack','orderTrackMaterial','financeLedger','mpsCost','mpsCostLine')
          OR (resource_code='supplySchedule' AND field_code IN ('scheduleLocked','occupied','available'))
          OR (resource_code REGEXP '^(supply(Issue|Extra|Refund)|cooperationProcess)(Create)?$' AND field_code='mpsId')
          OR (resource_code REGEXP '^(supply(Schedule|Progress|Outsource|Accept)(Create)?|stock[A-Za-z]+)$' AND field_code='mpsLineId'))))=0
      AND (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP '/(openapi|admin)/(order/track|finance/ledger|mps/cost|production/schedule|mps/order/executions)(/|$)')=0
);

-- 订单报表
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'DATA_ORDER_REPORT_ROOT','订单报表',1,@data_center_root,5,'BarChartOutlined',1,1,1);
SET @data_order_report_root = @menu_id;

-- 财务报表
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'DATA_FINANCE_REPORT_ROOT','财务报表',1,@data_center_root,20,'AccountBookOutlined',1,1,1);
SET @data_finance_report_root = @menu_id;

-- 生产订单进度
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'ORDER_TRACK','生产订单进度',2,@data_order_report_root,10,'/business/track/list','/business/track/list.vue','FileSearchOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'order:track:query','order:track:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,2,'order:track:export','order:track:export',@business_page,1,1,1);

-- 往来台账与季度对账
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'FINANCE_LEDGER','往来台账与季度对账',2,@data_finance_report_root,10,'/business/finance/ledger/list','/business/finance/ledger/list.vue','AccountBookOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询',3,@business_page,1,'finance:ledger:query','finance:ledger:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,2,'finance:ledger:export','finance:ledger:export',@business_page,1,1,1);

-- 制单成本核算
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'MPS_COST','制单成本核算',2,@supply_settlement_root,15,'/business/cost/list','/business/cost/list.vue','CalculatorOutlined',1,1,1);
SET @business_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询与试算',3,@business_page,1,'mps:cost:query','mps:cost:query',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','确认核算',3,@business_page,2,'mps:cost:confirm','mps:cost:confirm',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤销确认',3,@business_page,3,'mps:cost:revoke','mps:cost:revoke',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','核算历史',3,@business_page,4,'mps:cost:history','mps:cost:history',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出',3,@business_page,5,'mps:cost:export','mps:cost:export',@business_page,1,1,1);

-- 生产排产
SET @business_page = @supply_schedule;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','拆分排期',3,@business_page,8,'supply:schedule:split','supply:schedule:split',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','顺延',3,@business_page,9,'supply:schedule:shift','supply:schedule:shift',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','锁排',3,@business_page,10,'supply:schedule:lock','supply:schedule:lock',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','解锁',3,@business_page,11,'supply:schedule:unlock','supply:schedule:unlock',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询产能',3,@business_page,12,'supply:schedule:capacityQuery','supply:schedule:capacityQuery',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','新增产能',3,@business_page,13,'supply:schedule:capacityAdd','supply:schedule:capacityAdd',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','修改产能',3,@business_page,14,'supply:schedule:capacityUpdate','supply:schedule:capacityUpdate',@business_page,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导出排期',3,@business_page,15,'supply:schedule:exportPlan','supply:schedule:exportPlan',@business_page,1,1,1);
COMMIT;
