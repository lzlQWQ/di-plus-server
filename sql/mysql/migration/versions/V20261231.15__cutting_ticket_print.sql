-- 裁剪计划与工票。原 V20261229.92 注册核心操作，V20261229.190 排序 12 已由批量转入使用。
-- 先按 checks/裁剪工票打印菜单_核对.sql 核对 ready=1，停止菜单及授权写入。
-- 严格模式同一会话执行，预计仅新增 1 行。报错即停并回滚。任何其他行数都应停止升级核对。
START TRANSACTION;
SET @cut_print_parent = (
    SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='CUTTING_PLAN' AND p.menu_type=2 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/cutting/plan/list' AND p.component='/business/cutting/plan/list.vue'
      AND a.menu_type=3 AND a.perms_type=1 AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1
      AND a.api_perms='cutting:plan:query' AND a.web_perms=a.api_perms
    FOR UPDATE
);
SET @cut_print_id = (SELECT id FROM menu ORDER BY id DESC LIMIT 1 FOR UPDATE) + 1;
-- 再核对业务键及候选主键，冲突或重放时影响 0 行，不能把旧授权分配给新动作。
SET @cut_print_ready = (
    @cut_print_parent IS NOT NULL AND @cut_print_id IS NOT NULL
    AND (SELECT COUNT(*) FROM menu WHERE menu_no='CUTTING_PLAN' AND deleted=0)=1
    AND NOT EXISTS (
        SELECT 1 FROM menu
        WHERE (parent_id=@cut_print_parent AND (sort=13 OR menu_name='打印工票'))
           OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*cutting:plan:print[[:space:]]*(,|$)'
           OR parent_id=@cut_print_id OR context_menu_id=@cut_print_id
    )
    AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id=@cut_print_id)
    AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id=@cut_print_id)
    AND NOT EXISTS (SELECT 1 FROM open_endpoint WHERE route IN (
        'GET /admin/cutting/plan/{id}/ticket-labels','GET /openapi/cutting/plan/{id}/ticket-labels'
    ))
);
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @cut_print_id,'','打印工票',3,@cut_print_parent,13,'cutting:plan:print','cutting:plan:print',@cut_print_parent,1,1,1
FROM DUAL WHERE @cut_print_ready=1;
COMMIT;
