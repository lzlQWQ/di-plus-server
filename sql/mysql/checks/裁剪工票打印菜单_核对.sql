-- 只读。停写菜单和授权后执行，只有单行 ready=1 且已核对备份与历史版本时才可安装 V20261231.15。
-- 已安装时 ready=0，不得重新执行。计划菜单、查询权、排序、操作码、角色、人员及开放应用都不能冲突。
WITH target AS (
    SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='CUTTING_PLAN' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/cutting/plan/list' AND p.component='/business/cutting/plan/list.vue'
      AND a.menu_type=3 AND a.perms_type=1 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1
      AND a.api_perms='cutting:plan:query' AND a.web_perms=a.api_perms
), base AS (
    SELECT (SELECT CASE WHEN COUNT(*)=1 THEN MAX(id) END FROM target) AS plan_menu,
           (SELECT MAX(id)+1 FROM menu) AS next_menu
)
SELECT (
    base.plan_menu IS NOT NULL AND base.next_menu IS NOT NULL
    AND (SELECT COUNT(*) FROM menu WHERE menu_no='CUTTING_PLAN' AND deleted=0)=1
    AND NOT EXISTS (
        SELECT 1 FROM menu
        WHERE (parent_id=base.plan_menu AND (sort=13 OR menu_name='打印工票'))
           OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*cutting:plan:print[[:space:]]*(,|$)'
           OR parent_id=base.next_menu OR context_menu_id=base.next_menu
    )
    AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id=base.next_menu)
    AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id=base.next_menu)
    AND NOT EXISTS (SELECT 1 FROM open_endpoint WHERE route IN (
        'GET /admin/cutting/plan/{id}/ticket-labels','GET /openapi/cutting/plan/{id}/ticket-labels'
    ))
) AS ready
FROM base;
