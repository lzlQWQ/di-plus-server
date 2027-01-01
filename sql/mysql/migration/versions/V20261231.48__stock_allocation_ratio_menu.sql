-- V20261231.48 配货配比动作。仅 .47 已核对且 配货配比_核对.sql 的 B 节无冲突时执行一次。
-- 停写菜单与授权，使用严格模式同一会话，逐句核对。两次 INSERT 各增一行，任一步不符立即停止并回滚未提交事务。
-- 原授权不变，不预授角色、个人或开放应用。提交结果不明先核对，不得重放。
START TRANSACTION;
SET @stock_allocate = (
    SELECT p.id
    FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    JOIN menu e ON e.parent_id=p.id AND e.context_menu_id=p.id
    JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE r.menu_no='FINISHED_OUT_ROOT' AND r.menu_type=1 AND r.disabled_flag=0 AND r.visible_flag=1 AND r.deleted=0
      AND p.menu_no='STOCK_ALLOCATE' AND p.menu_type=2 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/stock/allocate/list' AND p.component='/business/stock/allocate/list.vue'
      AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
      AND q.api_perms='stock:allocate:query' AND q.web_perms=q.api_perms
      AND e.menu_type=3 AND e.deleted=0 AND e.disabled_flag=0 AND e.visible_flag=1 AND e.perms_type=1
      AND e.sort=51 AND e.api_perms='stock:allocate:pack' AND e.web_perms=e.api_perms
      AND a.menu_type=3 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1 AND a.perms_type=1
      AND a.sort=53 AND a.api_perms='stock:allocate:print' AND a.web_perms=a.api_perms
    FOR UPDATE
);
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','编辑配货配比',3,@stock_allocate,54,'stock:allocate:ratio','stock:allocate:ratio',@stock_allocate,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','按配比转出',3,@stock_allocate,55,'stock:allocate:ratioDispatch','stock:allocate:ratioDispatch',@stock_allocate,1,1,1);
COMMIT;
