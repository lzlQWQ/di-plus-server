-- 执行 V20261231.06 前停止菜单和授权写入。只读核对结果必须为单行且 ready 为 1。
-- 任何冲突须先核查原有主键、授权和脚本版本，不得替换现有操作或越过检查。
WITH parent AS (
    SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_ITEM' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/item/list' AND p.component='/business/product/item/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:item:query' AND a.web_perms=a.api_perms
), base AS (
    SELECT (SELECT CASE WHEN COUNT(*)=1 THEN MAX(id) END FROM parent) AS item_menu,
           (SELECT COALESCE(MAX(id),0) FROM menu) AS last_menu
)
SELECT (
        base.item_menu IS NOT NULL AND base.last_menu IS NOT NULL
        AND (SELECT COUNT(*) FROM menu WHERE menu_no='PRODUCT_ITEM' AND deleted=0)=1
        AND NOT EXISTS (
            SELECT 1 FROM menu
            WHERE (parent_id=base.item_menu AND (sort IN (284,285,286,287)
                OR menu_name IN ('审核款图行','撤审款图行','审核技术附件行','撤审技术附件行')))
                OR CONCAT_WS(',',web_perms,api_perms) REGEXP
                   '(^|,)[[:space:]]*product:item:(imagesRowApprove|imagesRowRevoke|attachmentsRowApprove|attachmentsRowRevoke)[[:space:]]*(,|$)'
                OR parent_id BETWEEN base.last_menu+1 AND base.last_menu+4
                OR context_menu_id BETWEEN base.last_menu+1 AND base.last_menu+4
        )
        AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id BETWEEN base.last_menu+1 AND base.last_menu+4)
        AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id BETWEEN base.last_menu+1 AND base.last_menu+4)
        AND NOT EXISTS (SELECT 1 FROM open_endpoint WHERE route IN (
             'PUT /admin/product/item/images/rows/approve','PUT /openapi/product/item/images/rows/approve',
             'PUT /admin/product/item/images/rows/revoke','PUT /openapi/product/item/images/rows/revoke',
             'PUT /admin/product/item/attachments/rows/approve','PUT /openapi/product/item/attachments/rows/approve',
             'PUT /admin/product/item/attachments/rows/revoke','PUT /openapi/product/item/attachments/rows/revoke'))
    ) AS ready
FROM base;
