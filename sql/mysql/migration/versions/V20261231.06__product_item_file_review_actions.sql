-- 依赖 V20261231.05，排序紧接技术资料审核。只新增四个操作，不写角色、人员、字段和开放应用授权。
-- 按 checks/款图及附件行审核菜单_核对.sql 确认唯一结果 ready=1 后执行。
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
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核款图行',3,@m_product_item,284,'product:item:imagesRowApprove','product:item:imagesRowApprove',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审款图行',3,@m_product_item,285,'product:item:imagesRowRevoke','product:item:imagesRowRevoke',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核技术附件行',3,@m_product_item,286,'product:item:attachmentsRowApprove','product:item:attachmentsRowApprove',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审技术附件行',3,@m_product_item,287,'product:item:attachmentsRowRevoke','product:item:attachmentsRowRevoke',@m_product_item,1,1,1);
COMMIT;
