-- 依赖主线 V20261231.06。仅登记三个独立操作，不写入角色、个人、字段、数据范围或开放应用授权。
-- 先按 sql/mysql/README.md 的“款号阶段权限升级”停写并单独完成只读预检。本脚本不防重放。
-- 同一严格模式会话执行，任何语句失败立即停止并回滚。另行逐项核对并授予所需款类后再切换应用。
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
VALUES (@menu_id,'','查询正式款',3,@m_product_item,288,'product:item:queryFormalItem','product:item:queryFormalItem',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查询设计款',3,@m_product_item,289,'product:item:queryDesignItem','product:item:queryDesignItem',@m_product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑正式款',3,@m_product_item,290,'product:item:editFormalItem','product:item:editFormalItem',@m_product_item,1,1,1);
COMMIT;
