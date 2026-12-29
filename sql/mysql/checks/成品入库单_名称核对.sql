-- V20261229.196 前后各执行一次。应始终恰好两行，每类一行，identity_ok=1，name_conflicts=0。
-- old_name、新名标志 new_name 从 1、0 变为 0、1。除名称和这两个标志外，所有列前后相同。
WITH targets AS (
    SELECT 'STOCK_SELFIN' AS target, m.id,
           _utf8mb4'自制成品入库单' COLLATE utf8mb4_0900_as_cs AS old_label,
           _utf8mb4'成品入库单' COLLATE utf8mb4_0900_as_cs AS new_label,
           (m.menu_no='STOCK_SELFIN' AND m.menu_type=2 AND p.menu_no='FINISHED_IN_ROOT'
            AND p.menu_type=1 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
            AND m.path='/business/stock/selfin/list'
            AND m.component='/business/stock/selfin/list.vue') AS matches_entry
    FROM menu m LEFT JOIN menu p ON p.id=m.parent_id
    WHERE m.deleted=0 AND (m.menu_no='STOCK_SELFIN' OR m.path='/business/stock/selfin/list'
                          OR m.component='/business/stock/selfin/list.vue')
    UNION ALL
    SELECT 'stock:transport:convert', a.id,
           _utf8mb4'转自制入库' COLLATE utf8mb4_0900_as_cs,
           _utf8mb4'转成品入库' COLLATE utf8mb4_0900_as_cs,
           (a.menu_type=3 AND a.perms_type=1 AND a.api_perms='stock:transport:convert' AND a.web_perms=a.api_perms
            AND a.context_menu_id=p.id AND p.menu_no='STOCK_TRANSPORT' AND p.menu_type=2 AND p.deleted=0
            AND p.disabled_flag=0 AND p.visible_flag=1
            AND p.path='/business/stock/transport/list' AND p.component='/business/stock/transport/list.vue')
    FROM menu a LEFT JOIN menu p ON p.id=a.parent_id
    WHERE a.deleted=0 AND CONCAT_WS(',',a.api_perms,a.web_perms)
          REGEXP '(^|,)[[:space:]]*stock:transport:convert[[:space:]]*(,|$)'
)
SELECT t.target, m.id, m.menu_name, m.menu_name=t.old_label AS old_name, m.menu_name=t.new_label AS new_name,
       COALESCE(t.matches_entry AND m.disabled_flag=0 AND m.visible_flag=1,0) AS identity_ok,
       (SELECT COUNT(*) FROM menu n WHERE n.parent_id=m.parent_id AND n.deleted=0 AND n.id<>m.id
          AND TRIM(n.menu_name) IN (t.old_label,t.new_label)) AS name_conflicts,
       m.parent_id, m.context_menu_id, m.sort, m.path, m.component, m.api_perms, m.web_perms,
       (SELECT COUNT(*) FROM role_menu r WHERE r.menu_id=m.id AND r.deleted=0) AS role_grants,
       (SELECT COUNT(*) FROM user_direct_permission u WHERE u.menu_id=m.id AND u.deleted=0) AS personal_grants
FROM targets t JOIN menu m ON m.id=t.id
ORDER BY t.target, m.id;
