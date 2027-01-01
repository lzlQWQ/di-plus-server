-- .52 已完成，先按制单成本归集动作_核对.sql 核对父页、菜单末号、排序冲突及悬空授权。
-- 停写菜单与授权，严格模式同一事务逐句执行一次，4 次插入各增 1 行。任一失败回滚未提交事务。
-- 仅新增动作，原核算及制单结案归集授权不变。提交不明时先核对，禁止重放。
START TRANSACTION;
SET @mps_cost = (
    SELECT p.id
    FROM menu r JOIN menu p ON p.parent_id=r.id
    JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    JOIN menu h ON h.parent_id=p.id AND h.context_menu_id=p.id
    JOIN menu c ON c.parent_id=p.id AND c.context_menu_id=p.id
    WHERE r.menu_no='FINANCE_COST_ROOT' AND r.menu_type=1 AND r.disabled_flag=0 AND r.visible_flag=1 AND r.deleted=0
      AND p.menu_no='MPS_COST' AND p.menu_type=2 AND p.sort=10 AND p.disabled_flag=0 AND p.visible_flag=1 AND p.deleted=0
      AND p.path='/business/cost/list' AND p.component='/business/cost/list.vue'
      AND q.menu_type=3 AND q.deleted=0 AND q.disabled_flag=0 AND q.visible_flag=1 AND q.perms_type=1
      AND q.sort=1 AND q.api_perms='mps:cost:query' AND q.web_perms=q.api_perms
      AND h.menu_type=3 AND h.deleted=0 AND h.disabled_flag=0 AND h.visible_flag=1 AND h.perms_type=1
      AND h.sort=4 AND h.api_perms='mps:cost:history' AND h.web_perms=h.api_perms
      AND c.menu_type=3 AND c.deleted=0 AND c.disabled_flag=0 AND c.visible_flag=1 AND c.perms_type=1
      AND c.sort=20 AND c.api_perms='mps:cost:collect' AND c.web_perms=c.api_perms
    FOR UPDATE
);
SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','查看分摊归集',3,@mps_cost,21,'mps:cost:allocation','mps:cost:allocation',@mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','采集分摊费用',3,@mps_cost,22,'mps:cost:aggregate','mps:cost:aggregate',@mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','核算结案',3,@mps_cost,23,'mps:cost:close','mps:cost:close',@mps_cost,1,1,1);
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
VALUES (@menu_id,'','核算解结',3,@mps_cost,24,'mps:cost:reopen','mps:cost:reopen',@mps_cost,1,1,1);
COMMIT;
