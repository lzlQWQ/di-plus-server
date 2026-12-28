-- V20261228.29 在原款号档案下追加四个独立审核操作，不改技术资料维护权限，不授予任何角色或个人。
-- 停写、备份并执行 checks/款号包装与费用审核_升级核对.sql。按版本在同一连接执行，遇错即停并回滚。
START TRANSACTION;
SET @product_item = (SELECT id FROM menu WHERE menu_no='PRODUCT_ITEM' AND menu_type=2 AND deleted=0 AND disabled_flag=0);

-- menu 只按主键唯一。若上级无效、前后端权限冲突或待分配编号命中历史授权，不分配主键，首次插入即失败。
SET @menu_id = (
    SELECT m.last_id FROM (
        SELECT COALESCE(MAX(id), 0) AS last_id,
               COUNT(CASE WHEN CONCAT_WS(',',web_perms,api_perms) REGEXP
                   '(^|,)[[:space:]]*product:item:(packApprove|packRevoke|feeApprove|feeRevoke)[[:space:]]*(,|$)'
                   THEN 1 END) AS conflicts
        FROM menu
    ) m
    WHERE m.conflicts=0 AND @product_item IS NOT NULL
      AND (SELECT COUNT(*) FROM role_menu WHERE deleted=0 AND menu_id BETWEEN m.last_id+1 AND m.last_id+4)=0
      AND (SELECT COUNT(*) FROM user_direct_permission WHERE deleted=0 AND menu_id BETWEEN m.last_id+1 AND m.last_id+4)=0
);

SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','包装审核',3,@product_item,23,'product:item:packApprove','product:item:packApprove',@product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','包装撤审',3,@product_item,24,'product:item:packRevoke','product:item:packRevoke',@product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','费用审核',3,@product_item,25,'product:item:feeApprove','product:item:feeApprove',@product_item,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','费用撤审',3,@product_item,26,'product:item:feeRevoke','product:item:feeRevoke',@product_item,1,1,1);
COMMIT;
