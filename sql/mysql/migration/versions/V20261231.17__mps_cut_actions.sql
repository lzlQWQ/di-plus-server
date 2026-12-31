-- 主线 V20261231.17，依赖 V20261231.16。本脚本不防重放。请先按 checks/生产制单开裁许可_核对.sql 核对两项候选主键。
-- 严格模式、同一连接，停止菜单和授权写入。预期插入 2 行，其他结果停止核查，失败回滚。绝不补角色、人员或应用授权。
START TRANSACTION;
SET @cut_mps_parent = (
    SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='MPS_ORDER' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/mps/order/list' AND p.component='/business/mps/order/list.vue'
      AND a.menu_type=3 AND a.perms_type=1 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1
      AND a.api_perms='mps:order:query' AND a.web_perms=a.api_perms
    FOR UPDATE
);
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','允许开裁',3,@cut_mps_parent,53,'mps:order:allowCut','mps:order:allowCut',@cut_mps_parent,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','取消开裁',3,@cut_mps_parent,54,'mps:order:cancelCut','mps:order:cancelCut',@cut_mps_parent,1,1,1);
COMMIT;
