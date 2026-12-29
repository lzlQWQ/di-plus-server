-- V20261229.115 单行只读核对。完成 .92 后停写备份，执行前和提交前各运行一次。
-- target_id 非空且前后一致。matches_count 为 1。visible_flag、disabled_flag 从 1、0 变为 0、1。
-- 其余七列均应为 0。另与备份逐列比对，只有目标操作的可见、禁用状态允许变化。
WITH candidates AS (
    SELECT a.id,a.parent_id,a.visible_flag,a.disabled_flag
    FROM menu g JOIN menu p ON p.parent_id=g.id JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE g.menu_no='BASIC_ROOT' AND g.menu_type=1 AND g.deleted=0
      AND p.menu_no='BASIC_PALLET' AND p.menu_type=2 AND p.deleted=0
      AND p.path='/business/basic/pallet/list' AND p.component='/business/basic/pallet/list.vue'
      AND a.menu_type=3 AND a.perms_type=1 AND a.menu_no='' AND a.menu_name='调用 Webhook' AND a.sort=208
      AND a.api_perms='design:basicPallet:webhook' AND a.web_perms=a.api_perms AND a.deleted=0
), target AS (
    SELECT MIN(id) AS target_id,MIN(parent_id) AS page_id,COUNT(*) AS matches_count,
           MIN(visible_flag) AS visible_flag,MIN(disabled_flag) AS disabled_flag
    FROM candidates
)
SELECT t.target_id,t.matches_count,t.visible_flag,t.disabled_flag,
       (SELECT COUNT(*) FROM menu WHERE (menu_no='BASIC_PALLET' AND deleted=0 AND id<>t.page_id)
            OR (id<>t.target_id AND ((parent_id=t.page_id AND deleted=0 AND (sort=208 OR menu_name='调用 Webhook'))
                OR CONCAT_WS(',',api_perms,web_perms) REGEXP '(^|,)[[:space:]]*design:basicPallet:webhook[[:space:]]*(,|$)'))) AS conflicts,
       (SELECT COUNT(*) FROM menu WHERE parent_id=t.target_id OR context_menu_id=t.target_id) AS stray_links,
       (SELECT COUNT(*) FROM role_menu WHERE menu_id=t.target_id) AS role_grants,
       (SELECT COUNT(*) FROM user_direct_permission WHERE menu_id=t.target_id) AS direct_grants,
       (SELECT COUNT(*) FROM role_field_permission WHERE deleted=0 AND resource_code='automation'
           AND field_code='ext_accountCheckAutoWmsOutVoucher') AS role_fields,
       (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND resource_code='automation'
           AND field_code='ext_accountCheckAutoWmsOutVoucher') AS direct_fields,
       (SELECT COUNT(*) FROM open_endpoint WHERE route IN
           ('POST /openapi/pageFields/basicPallet/webhook-events','POST /admin/pageFields/basicPallet/webhook-events')) AS endpoint_grants
FROM target t;
