-- 在 .42 的两条 ALTER 均核对完成后使用。先执行 样品订单转外协_核对.sql 并记录页号、菜单最大号及原授权摘要。
-- 严格模式下停写菜单、授权和业务，同一连接仅执行一次。遇错或影响行数非一时停止，未提交事务回滚。
-- 只新增样品订单页操作，不修改业务单、原有操作和授权。不得重复执行。
START TRANSACTION;
SET @sample_order = (
    SELECT p.id FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE r.menu_no='SAMPLE_ROOT' AND r.menu_type=1 AND r.disabled_flag=0 AND r.visible_flag=1 AND r.deleted=0
      AND p.menu_no='SAMPLE_ORDER' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/sample/order/list' AND p.component='/business/sample/order/list.vue'
      AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
      AND q.api_perms='sample:order:query' AND q.web_perms=q.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.api_perms='sample:order:transferProduction' AND e.web_perms=e.api_perms
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.sort=59 AND a.api_perms='sample:order:stockReverse' AND a.web_perms=a.api_perms
    FOR UPDATE
);
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按样单建外协单',3,@sample_order,60,'sample:order:transferProcess','sample:order:transferProcess',@sample_order,1,1,1);
COMMIT;
