-- 依赖 V20261231.03 和款号档案菜单。只新增尺寸表及工艺说明的四个操作，不写角色、个人或开放应用授权。
-- 执行前核实父菜单唯一、四个权限码和排序位均未使用、待用菜单主键无遗留授权。
-- 同一严格模式会话执行，遇错立即停止并回滚。已安装的环境不得重放。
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
VALUES (@menu_id,'','审核尺寸表',3,@m_product_item,280,'product:item:measurementsApprove','product:item:measurementsApprove',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审尺寸表',3,@m_product_item,281,'product:item:measurementsRevoke','product:item:measurementsRevoke',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','审核工艺说明',3,@m_product_item,282,'product:item:craftsApprove','product:item:craftsApprove',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','撤审工艺说明',3,@m_product_item,283,'product:item:craftsRevoke','product:item:craftsRevoke',@m_product_item,1,1,1);
COMMIT;
