-- V20261228.29 停写后、恢复业务前各核对一次。任一数量异常即停止，核对备份与已应用版本。
-- 1. 共四行，每行 page_count、enabled_count 均为 1。occupied_count 和 valid_count 升级前均为 0，升级后均为 1。
WITH expected AS (
    SELECT CONVERT(permission_code USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS permission_code,
           CONVERT(action_name USING utf8mb4) COLLATE utf8mb4_0900_as_cs AS action_name,
           sort_no
    FROM (VALUES
        ROW('product:item:packApprove','包装审核',23),
        ROW('product:item:packRevoke','包装撤审',24),
        ROW('product:item:feeApprove','费用审核',25),
        ROW('product:item:feeRevoke','费用撤审',26)
    ) AS items(permission_code,action_name,sort_no)
)
SELECT e.permission_code,e.action_name,
       COUNT(DISTINCT p.id) AS page_count,
       COUNT(DISTINCT CASE WHEN p.disabled_flag=0 THEN p.id END) AS enabled_count,
       COUNT(DISTINCT a.id) AS occupied_count,
       COUNT(DISTINCT CASE WHEN a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1
                             AND a.parent_id=p.id AND a.context_menu_id=p.id AND a.perms_type=1
                             AND a.api_perms=e.permission_code AND a.web_perms=e.permission_code
                             AND a.menu_name=e.action_name AND a.sort=e.sort_no THEN a.id END) AS valid_count
FROM expected e
LEFT JOIN menu p ON p.menu_no='PRODUCT_ITEM' AND p.menu_type=2 AND p.deleted=0
LEFT JOIN menu a ON CONCAT_WS(',',a.web_perms,a.api_perms) REGEXP CONCAT('(^|,)[[:space:]]*',e.permission_code,'[[:space:]]*(,|$)')
GROUP BY e.permission_code,e.action_name,e.sort_no
ORDER BY e.sort_no;

-- 2. 从包装审核起连续四个编号。menu_count 从 0 变为 4，两个 grants 始终为 0。
-- 与备份逐行比对原角色、个人、字段、范围及开放平台授权，核实旧授权不变。
WITH first_action AS (
    SELECT COALESCE(MIN(CASE WHEN web_perms='product:item:packApprove' THEN id END),MAX(id)+1) AS first_id FROM menu
)
SELECT first_id,first_id+3 AS last_id,
       (SELECT COUNT(*) FROM menu WHERE id BETWEEN first_id AND first_id+3) AS menu_count,
       (SELECT COUNT(*) FROM role_menu WHERE deleted=0 AND menu_id BETWEEN first_id AND first_id+3) AS role_grants,
       (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND menu_id BETWEEN first_id AND first_id+3) AS direct_grants
FROM first_action;
