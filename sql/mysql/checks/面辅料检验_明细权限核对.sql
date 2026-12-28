-- V20261228.72 只读核对。停写备份后及升级完成恢复服务前各执行一次，任一差异均需停止复核。
-- 1. 若在 .61 之前预检，预留 .69 的 85 个菜单主键。若在 .71 后预检，从当前最大菜单主键分配。
-- occupied_keys、block_size 应由 0 变为 2，后面三项始终为 0。
WITH start_menu AS (
    SELECT COALESCE(MIN(CASE WHEN api_perms='design:supplyFabricQuality:rows' THEN id END)-1,
           MAX(id)+CASE WHEN COUNT(CASE WHEN menu_no='ORDER_TASK' THEN 1 END)=0 THEN 85 ELSE 0 END) AS last_id
    FROM menu
)
SELECT m.last_id+1 AS first_id,m.last_id+2 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE CONCAT_WS(',',web_perms,api_perms) REGEXP
           '(^|,)[[:space:]]*design:supply(Fabric|Accessory)Quality:rows[[:space:]]*(,|$)') AS occupied_keys,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN m.last_id+1 AND m.last_id+2) AS block_size,
       (SELECT COUNT(*) FROM menu WHERE parent_id BETWEEN m.last_id+1 AND m.last_id+2
           OR context_menu_id BETWEEN m.last_id+1 AND m.last_id+2) AS stray_links,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+2) AS role_grants,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN m.last_id+1 AND m.last_id+2) AS direct_grants
FROM start_menu m;

-- 2. 各页的菜单、编辑权限与布局组合数 prerequisites 始终为 1。两行的 occupied_slots、valid_count 均由 0 变为 1。
-- 另与备份逐行对比原布局、菜单和授权，不得重建或覆盖原有设计。
WITH expected AS (
    SELECT CONVERT(page_no USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS page_no,
           CONVERT(resource_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS resource_code,
           CONVERT(route USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS route
    FROM (VALUES
        ROW('SUPPLY_FABRIC_QUALITY','supplyFabricQuality','/business/supply/fabric-quality/list'),
        ROW('SUPPLY_ACCESSORY_QUALITY','supplyAccessoryQuality','/business/supply/accessory-quality/list')
    ) AS items(page_no,resource_code,route)
)
SELECT CONCAT('design:',e.resource_code,':rows') AS permission_code,
       COUNT(DISTINCT p.id,b.id,d.id) AS prerequisites,COUNT(a.id) AS occupied_slots,
       COUNT(CASE WHEN a.context_menu_id=p.id AND a.menu_type=3 AND a.perms_type=1
           AND a.visible_flag=1 AND a.disabled_flag=0 AND a.menu_name='明细列管理' AND a.sort=205
           AND a.api_perms=CONCAT('design:',e.resource_code,':rows') AND a.web_perms=a.api_perms THEN 1 END) AS valid_count
FROM expected e
LEFT JOIN menu p ON p.menu_no=e.page_no AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
    AND p.path=e.route AND p.component=CONCAT(e.route,'.vue')
LEFT JOIN menu b ON b.parent_id=p.id AND b.context_menu_id=p.id AND b.menu_type=3 AND b.deleted=0
    AND b.disabled_flag=0 AND b.perms_type=1 AND b.api_perms=CONCAT('design:',e.resource_code,':edit') AND b.web_perms=b.api_perms
LEFT JOIN support_page_design d ON d.resource_code=e.resource_code
LEFT JOIN menu a ON a.parent_id=p.id AND a.deleted=0 AND (a.sort=205 OR a.menu_name='明细列管理')
GROUP BY e.resource_code ORDER BY e.resource_code;
