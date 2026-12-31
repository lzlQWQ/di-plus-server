-- 依赖 V20261231.05，排序紧接技术资料审核。只新增四个操作，不写角色、人员、字段和开放应用授权。
-- 停止菜单及授权写入。在同一严格模式会话执行，任一步报错立即停止并回滚，已安装环境不得重放。
START TRANSACTION;
SET @m_product_item = (
    SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='PRODUCT_ITEM' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/item/list' AND p.component='/business/product/item/list.vue'
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.api_perms='product:item:query' AND a.web_perms=a.api_perms
    FOR UPDATE
);
SET @menu_id = (SELECT id FROM menu ORDER BY id DESC LIMIT 1 FOR UPDATE);
SET @item_file_action_guard = NULL;
-- 遇到任一冲突即拒绝整批，包括已软删操作残留和新增主键上已有的授权。
SET @item_file_action_guard = (
    SELECT 1 UNION ALL SELECT 0 WHERE NOT (
        @m_product_item IS NOT NULL AND @menu_id IS NOT NULL
        AND (SELECT COUNT(*) FROM menu WHERE menu_no='PRODUCT_ITEM' AND deleted=0)=1
        AND NOT EXISTS (
            SELECT 1 FROM menu
            WHERE (parent_id=@m_product_item AND (sort IN (284,285,286,287)
                OR menu_name IN ('审核款图行','撤审款图行','审核技术附件行','撤审技术附件行')))
                OR CONCAT_WS(',',web_perms,api_perms) REGEXP
                   '(^|,)[[:space:]]*product:item:(imagesRowApprove|imagesRowRevoke|attachmentsRowApprove|attachmentsRowRevoke)[[:space:]]*(,|$)'
                OR parent_id BETWEEN @menu_id+1 AND @menu_id+4
                OR context_menu_id BETWEEN @menu_id+1 AND @menu_id+4
        )
        AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id BETWEEN @menu_id+1 AND @menu_id+4)
        AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id BETWEEN @menu_id+1 AND @menu_id+4)
        AND NOT EXISTS (SELECT 1 FROM open_endpoint WHERE route IN (
             'PUT /admin/product/item/images/rows/approve','PUT /openapi/product/item/images/rows/approve',
             'PUT /admin/product/item/images/rows/revoke','PUT /openapi/product/item/images/rows/revoke',
             'PUT /admin/product/item/attachments/rows/approve','PUT /openapi/product/item/attachments/rows/approve',
             'PUT /admin/product/item/attachments/rows/revoke','PUT /openapi/product/item/attachments/rows/revoke'))
    )
);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','审核款图行',3,@m_product_item,284,'product:item:imagesRowApprove','product:item:imagesRowApprove',@m_product_item,1,1,1
WHERE @item_file_action_guard=1;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','撤审款图行',3,@m_product_item,285,'product:item:imagesRowRevoke','product:item:imagesRowRevoke',@m_product_item,1,1,1
WHERE @item_file_action_guard=1;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','审核技术附件行',3,@m_product_item,286,'product:item:attachmentsRowApprove','product:item:attachmentsRowApprove',@m_product_item,1,1,1
WHERE @item_file_action_guard=1;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','撤审技术附件行',3,@m_product_item,287,'product:item:attachmentsRowRevoke','product:item:attachmentsRowRevoke',@m_product_item,1,1,1
WHERE @item_file_action_guard=1;
COMMIT;
