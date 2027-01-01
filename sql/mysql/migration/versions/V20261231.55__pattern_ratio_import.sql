-- .54 完成且版单尺码比_核对.sql 前置条件全部符合后执行一次，暂停菜单和授权写入。
-- 严格模式，同一会话单句顺序执行。父页应唯一，INSERT 仅一行，任何异常立即停止并回滚未提交事务。
-- 不预授角色、个人或开放应用。提交异常先只读核对，禁止自动重放。
START TRANSACTION;
SET @product_pattern = (
    SELECT p.id
    FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    JOIN menu c ON c.parent_id=p.id AND c.context_menu_id=p.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE r.menu_no='DEVELOPMENT_ROOT' AND r.menu_type=1 AND r.disabled_flag=0 AND r.visible_flag=1 AND r.deleted=0
      AND p.menu_no='PRODUCT_PATTERN' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/product/pattern/list' AND p.component='/business/product/pattern/list.vue'
      AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
      AND q.sort=1 AND q.api_perms='product:pattern:query' AND q.web_perms=q.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.sort=3 AND e.api_perms='product:pattern:update' AND e.web_perms=e.api_perms
      AND c.menu_type=3 AND c.deleted=0 AND c.disabled_flag=0 AND c.visible_flag=1 AND c.perms_type=1
      AND c.sort=12 AND c.api_perms='product:pattern:import' AND c.web_perms=c.api_perms
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.sort=15 AND a.api_perms='product:pattern:copyIe' AND a.web_perms=a.api_perms
    FOR UPDATE
);
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','导入版单尺码比',3,@product_pattern,16,'product:pattern:importSizeRatios','product:pattern:importSizeRatios',@product_pattern,1,1,1);
COMMIT;
