-- V20261228.60 只读核对。在停写备份后、升级完成恢复服务前各执行一次，任一差异均需停止复核。
-- 1. 三个前置菜单和三个来源布局。前后均为 1、1、1、3，另与备份逐行比对布局内容、顺序及原授权。
SELECT (SELECT COUNT(*) FROM menu WHERE menu_no='DATA_CENTER_ROOT'
        AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0) AS data_root,
       (SELECT COUNT(*) FROM menu WHERE menu_no='SUPPLY_SETTLEMENT_ROOT'
        AND menu_type=1 AND disabled_flag=0 AND visible_flag=1 AND deleted=0) AS finance_root,
       (SELECT COUNT(*) FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_SCHEDULE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/supply/schedule/list' AND p.component='/business/supply/schedule/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.perms_type=1
      AND a.api_perms='supply:schedule:export' AND a.web_perms=a.api_perms) AS schedule_export,
       (SELECT COUNT(DISTINCT resource_code) FROM support_page_design WHERE resource_code IN ('productionOrder','mpsOrder','supplySchedule')) AS source_layouts;

-- 2. occupied_keys 和 block_size 由 0 变为 22。stray_links 及其后各项始终为 0。
WITH start_menu AS (
    SELECT COALESCE(MIN(CASE WHEN menu_no='DATA_ORDER_REPORT_ROOT' THEN id END)-1,MAX(id),0) AS last_id FROM menu
)
SELECT m.last_id+1 AS first_id,m.last_id+22 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE menu_no IN ('DATA_ORDER_REPORT_ROOT','DATA_FINANCE_REPORT_ROOT','ORDER_TRACK','FINANCE_LEDGER','MPS_COST')
          OR path REGEXP '^/business/(track|finance/ledger|cost)(/|$)'
          OR component REGEXP '^/business/(track|finance/ledger|cost)(/|$)'
          OR CONCAT_WS(',',web_perms,api_perms) REGEXP CONCAT(
              '(^|,)[[:space:]]*((order:track|finance:ledger|mps:cost):|',
              'supply:schedule:(split|shift|lock|unlock|capacityQuery|capacityAdd|capacityUpdate|exportPlan)[[:space:]]*(,|$))')) AS occupied_keys,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN m.last_id+1 AND m.last_id+22) AS block_size,
       (SELECT COUNT(*) FROM menu WHERE id NOT BETWEEN m.last_id+1 AND m.last_id+22
          AND (parent_id BETWEEN m.last_id+1 AND m.last_id+22 OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+22)) AS stray_links,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+22) AS role_grants,
       (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND (resource_code IN ('orderTrack','orderTrackMaterial','financeLedger','mpsCost','mpsCostLine')
          OR (resource_code='supplySchedule' AND field_code IN ('scheduleLocked','occupied','available'))
          OR (resource_code REGEXP '^(supply(Issue|Extra|Refund)|cooperationProcess)(Create)?$' AND field_code='mpsId')
          OR (resource_code REGEXP '^(supply(Schedule|Progress|Outsource|Accept)(Create)?|stock[A-Za-z]+)$' AND field_code='mpsLineId'))) AS role_fields,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+22 OR (deleted=0 AND (resource_code IN ('orderTrack','orderTrackMaterial','financeLedger','mpsCost','mpsCostLine')
          OR (resource_code='supplySchedule' AND field_code IN ('scheduleLocked','occupied','available'))
          OR (resource_code REGEXP '^(supply(Issue|Extra|Refund)|cooperationProcess)(Create)?$' AND field_code='mpsId')
          OR (resource_code REGEXP '^(supply(Schedule|Progress|Outsource|Accept)(Create)?|stock[A-Za-z]+)$' AND field_code='mpsLineId')))) AS direct_grants,
       (SELECT COUNT(*) FROM open_endpoint WHERE route REGEXP '/(openapi|admin)/(order/track|finance/ledger|mps/cost|production/schedule|mps/order/executions)(/|$)') AS application_grants
FROM start_menu m;

-- 3. 目录及页面共 5 行。occupied_slots 和 valid_count 均由 0 变为 1。
WITH expected AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(title USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS title,
           CONVERT(root_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS root_no,sort_no,
           CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route
    FROM (VALUES
        ROW('DATA_ORDER_REPORT_ROOT','订单报表','DATA_CENTER_ROOT',5,''),
        ROW('DATA_FINANCE_REPORT_ROOT','财务报表','DATA_CENTER_ROOT',20,''),
        ROW('ORDER_TRACK','生产订单进度','DATA_ORDER_REPORT_ROOT',10,'/business/track/list'),
        ROW('FINANCE_LEDGER','往来台账与季度对账','DATA_FINANCE_REPORT_ROOT',10,'/business/finance/ledger/list'),
        ROW('MPS_COST','制单成本核算','SUPPLY_SETTLEMENT_ROOT',15,'/business/cost/list')
    ) AS items(page_no,title,root_no,sort_no,route)
)
SELECT e.page_no,COUNT(p.id) AS occupied_slots,
       COUNT(CASE WHEN p.menu_no=e.page_no AND p.menu_name=e.title AND p.visible_flag=1 AND p.disabled_flag=0
           AND p.sort=e.sort_no AND p.perms_type=1
           AND ((e.route='' AND p.menu_type=1) OR
                (e.route<>'' AND p.menu_type=2 AND p.path=e.route AND p.component=CONCAT(e.route,'.vue')))
           THEN 1 END) AS valid_count
FROM expected e
LEFT JOIN menu r ON r.menu_no=e.root_no AND r.menu_type=1 AND r.deleted=0 AND r.disabled_flag=0 AND r.visible_flag=1
LEFT JOIN menu p ON p.parent_id=r.id AND p.deleted=0 AND p.menu_type IN (1,2)
    AND (p.sort=e.sort_no OR p.menu_name=e.title)
GROUP BY e.page_no ORDER BY e.page_no;

-- 4. 操作点共 17 行。occupied_slots 和 valid_count 均由 0 变为 1，原动态字段导出保持独立。
WITH expected AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(permission_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS permission_code,
           CONVERT(action_name USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS action_name,sort_no
    FROM (VALUES
        ROW('ORDER_TRACK','order:track:query','查询',1),
        ROW('ORDER_TRACK','order:track:export','导出',2),
        ROW('FINANCE_LEDGER','finance:ledger:query','查询',1),
        ROW('FINANCE_LEDGER','finance:ledger:export','导出',2),
        ROW('MPS_COST','mps:cost:query','查询与试算',1),
        ROW('MPS_COST','mps:cost:confirm','确认核算',2),
        ROW('MPS_COST','mps:cost:revoke','撤销确认',3),
        ROW('MPS_COST','mps:cost:history','核算历史',4),
        ROW('MPS_COST','mps:cost:export','导出',5),
        ROW('SUPPLY_SCHEDULE','supply:schedule:split','拆分排期',8),
        ROW('SUPPLY_SCHEDULE','supply:schedule:shift','顺延',9),
        ROW('SUPPLY_SCHEDULE','supply:schedule:lock','锁排',10),
        ROW('SUPPLY_SCHEDULE','supply:schedule:unlock','解锁',11),
        ROW('SUPPLY_SCHEDULE','supply:schedule:capacityQuery','查询产能',12),
        ROW('SUPPLY_SCHEDULE','supply:schedule:capacityAdd','新增产能',13),
        ROW('SUPPLY_SCHEDULE','supply:schedule:capacityUpdate','修改产能',14),
        ROW('SUPPLY_SCHEDULE','supply:schedule:exportPlan','导出排期',15)
    ) AS items(page_no,permission_code,action_name,sort_no)
)
SELECT e.page_no,e.permission_code,e.action_name,COUNT(a.id) AS occupied_slots,
       COUNT(CASE WHEN a.context_menu_id=p.id AND a.menu_type=3 AND a.perms_type=1
           AND a.visible_flag=1 AND a.disabled_flag=0
           AND a.api_perms=e.permission_code AND a.web_perms=e.permission_code
           AND a.menu_name=e.action_name AND a.sort=e.sort_no THEN 1 END) AS valid_count
FROM expected e
LEFT JOIN menu p ON p.menu_no=e.page_no AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0
LEFT JOIN menu a ON a.parent_id=p.id AND a.deleted=0 AND (a.menu_name=e.action_name OR a.sort=e.sort_no)
GROUP BY e.page_no,e.permission_code,e.action_name,e.sort_no
ORDER BY e.page_no,e.sort_no;
