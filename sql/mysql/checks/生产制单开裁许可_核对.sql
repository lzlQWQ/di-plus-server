-- 主线 .16 前以及 .17 前只读预检。完整核对升级说明，先停止菜单、业务及授权写入。
-- .16 前四个 flag 相关计数各为 0，.16 后各为 1。其余预期值见列名或说明。
SELECT
    (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='mps_order'
        AND column_name IN ('closed_by_production','status','total_quantity','version')) AS required_columns_expect_4,
    (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='mps_order'
        AND column_name='cut_allowed_flag') AS flag_columns,
    (SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema=DATABASE()
        AND constraint_type='CHECK' AND constraint_name='chk_mps_cut_allowance') AS flag_checks,
    (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE()
        AND table_name='mps_order' AND column_name='cut_allowed_flag' AND is_nullable='NO'
        AND column_default='0' AND data_type='tinyint' AND column_type LIKE '%unsigned%') AS valid_flag_columns,
    (SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema=DATABASE()
        AND table_name='mps_order' AND constraint_type='CHECK' AND constraint_name='chk_mps_cut_allowance'
        AND enforced='YES') AS enforced_flag_checks,
    (SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema=DATABASE()
        AND table_name='mps_order' AND constraint_type='CHECK'
        AND constraint_name IN ('chk_mps_total','chk_mps_close_status','chk_mps_order_close_origin')
        AND enforced='YES') AS required_checks_expect_3,
    (SELECT COUNT(*) FROM business_automation WHERE id=1 AND JSON_TYPE(settings)='OBJECT'
        AND NOT JSON_CONTAINS_PATH(settings,'one','$.mpsToCut')) AS default_off_expect_1;

-- parent_count 和 query_count 必须为 1，记录父键。首尾候选主键按目标库计算，不能沿用其他环境主键。
WITH mps_page AS (
    SELECT id FROM menu WHERE menu_no='MPS_ORDER' AND menu_type=2 AND deleted=0 AND disabled_flag=0 AND visible_flag=1
        AND path='/business/mps/order/list' AND component='/business/mps/order/list.vue'
), boundary AS (
    SELECT MAX(id)+1 AS first_id, MAX(id)+2 AS last_id FROM menu
)
SELECT (SELECT COUNT(*) FROM menu WHERE menu_no='MPS_ORDER' AND deleted=0) AS active_codes_expect_1,
    (SELECT COUNT(*) FROM mps_page) AS parent_count, (SELECT MIN(id) FROM mps_page) AS parent_id,
    (SELECT COUNT(*) FROM menu a JOIN mps_page p ON a.parent_id=p.id AND a.context_menu_id=p.id
        WHERE a.api_perms='mps:order:query' AND a.web_perms=a.api_perms AND a.menu_type=3
            AND a.perms_type=1 AND a.deleted=0 AND a.visible_flag=1 AND a.disabled_flag=0) AS query_count,
    first_id,last_id,
    (SELECT COUNT(*) FROM menu WHERE (parent_id IN (SELECT id FROM mps_page) AND (sort IN (53,54) OR menu_name IN ('允许开裁','取消开裁')))
        OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*mps:order:(allowCut|cancelCut)[[:space:]]*(,|$)'
        OR parent_id BETWEEN first_id AND last_id OR context_menu_id BETWEEN first_id AND last_id) AS menu_conflicts_expect_0,
    (SELECT COUNT(*) FROM role_menu WHERE menu_id BETWEEN first_id AND last_id) AS role_conflicts_expect_0,
    (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id BETWEEN first_id AND last_id) AS user_conflicts_expect_0,
    (SELECT COUNT(*) FROM open_endpoint WHERE route IN (
        'POST /admin/mps/order/transitions/allowCut','POST /admin/mps/order/transitions/cancelCut',
        'POST /openapi/mps/order/transitions/allowCut','POST /openapi/mps/order/transitions/cancelCut'
    )) AS route_conflicts_expect_0
FROM boundary;

-- 两阶段通用检查。未升级前 actions 和 exact_actions 预期为 0，.17 完成后均为 2。
-- 如出现半套、重复或预置授权请停止。升级窗口之外已按需授权后请按实际授权审计。
WITH actions AS (
    SELECT p.id AS page_id,a.id,a.context_menu_id,a.menu_type,a.perms_type,a.deleted,a.disabled_flag,
        a.visible_flag,a.api_perms,a.web_perms,a.sort,a.menu_name
    FROM menu a JOIN menu p ON p.id=a.parent_id
    WHERE p.menu_no='MPS_ORDER' AND p.menu_type=2 AND p.deleted=0
      AND (a.api_perms IN ('mps:order:allowCut','mps:order:cancelCut')
        OR a.web_perms IN ('mps:order:allowCut','mps:order:cancelCut'))
)
SELECT COUNT(*) AS actions,
    COUNT(DISTINCT CASE WHEN context_menu_id=page_id AND menu_type=3 AND perms_type=1
        AND deleted=0 AND disabled_flag=0 AND visible_flag=1 AND api_perms=web_perms
        AND ((sort=53 AND menu_name='允许开裁' AND api_perms='mps:order:allowCut')
          OR (sort=54 AND menu_name='取消开裁' AND api_perms='mps:order:cancelCut'))
        THEN api_perms END) AS exact_actions,
    (SELECT COUNT(*) FROM role_menu WHERE menu_id IN (SELECT id FROM actions)) AS added_role_bindings_expect_0,
    (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id IN (SELECT id FROM actions)) AS added_user_bindings_expect_0
FROM actions;

-- 与备份比对数量和版本。首次升级前后业务状态、数量和版本不应改变。
SELECT status,deleted,COUNT(*) AS documents, SUM(total_quantity) AS total_pieces,SUM(version) AS version_sum
FROM mps_order GROUP BY status,deleted ORDER BY status,deleted;
-- 仅在 .16 完成后单独执行以下注释中的查询，首次启用前非零许可应为 0。
-- SELECT COUNT(*) AS enabled_before_release_expect_0 FROM mps_order WHERE cut_allowed_flag<>0;
