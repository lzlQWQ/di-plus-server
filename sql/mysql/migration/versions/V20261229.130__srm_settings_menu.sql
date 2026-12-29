-- 依赖 V20261229.129。暂停菜单和授权写入，严格模式下同一会话执行，遇错停止并回滚。
-- 只新增供应商配置导航；原操作点保留主键及权限码，原查看权继续用于两个页面。无默认授权。
START TRANSACTION;
SET @srm_support = (
    SELECT p.id FROM menu p JOIN menu c ON c.parent_id=p.id
    WHERE p.menu_no='SUPPORT_ROOT' AND p.menu_type=1 AND p.deleted=0 AND p.disabled_flag=0 AND p.visible_flag=1
      AND c.menu_no='SUPPORT_CONFIG' AND c.menu_type=2 AND c.deleted=0 AND c.path='/support/config/list'
);
SET @srm_rules = (
    SELECT p.id FROM menu p JOIN menu a ON a.parent_id=p.id AND a.context_menu_id=p.id
    WHERE p.menu_no='SRM_RULES' AND p.menu_name='评分与公司配置' AND p.menu_type=2 AND p.deleted=0
      AND p.path='/business/srm/rules/list' AND p.component='/business/srm/rules/list.vue'
      AND a.menu_type=3 AND a.api_perms='srm:rules:query' AND a.web_perms=a.api_perms AND a.deleted=0
);
SET @srm_org = (
    SELECT id FROM menu WHERE parent_id=@srm_rules AND context_menu_id=@srm_rules AND menu_type=3
      AND api_perms='srm:rules:settings' AND web_perms=api_perms AND deleted=0
);
SET @srm_switch = (
    SELECT id FROM menu WHERE parent_id=@srm_rules AND context_menu_id=@srm_rules AND menu_type=3
      AND api_perms='srm:rules:switch' AND web_perms=api_perms AND deleted=0
);
SET @menu_id = (SELECT COALESCE(MAX(id),0) FROM menu);
SET @menu_id = @menu_id + 1;
-- 依赖缺失、重放、同名同路由或残留授权，均在写入前中止。
SET @srm_settings_gate = (SELECT 1 UNION ALL SELECT 0 WHERE
    @srm_support IS NULL OR @srm_rules IS NULL OR @srm_org IS NULL OR @srm_switch IS NULL
    OR EXISTS (SELECT 1 FROM menu WHERE menu_no='SRM_SETTINGS' OR path='/support/srm-settings/list'
        OR component='/support/srm-settings/list.vue'
        OR (deleted=0 AND parent_id=@srm_support AND menu_name='供应商配置')
        OR (deleted=0 AND parent_id=(SELECT parent_id FROM menu WHERE id=@srm_rules) AND menu_name='评分规则')
        OR parent_id=@menu_id OR context_menu_id=@menu_id)
    OR EXISTS (SELECT 1 FROM role_menu WHERE menu_id=@menu_id)
    OR EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id=@menu_id));

INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,path,component,icon,perms_type,create_by,update_by)
VALUES (@menu_id,'SRM_SETTINGS','供应商配置',2,@srm_support,115,'/support/srm-settings/list',
        '/support/srm-settings/list.vue','SettingOutlined',1,1,1);
UPDATE menu SET menu_name='评分规则', icon='ProfileOutlined'
WHERE id=@srm_rules AND menu_no='SRM_RULES' AND menu_name='评分与公司配置' AND deleted=0;
SET @srm_renamed = ROW_COUNT();
UPDATE menu SET parent_id=@menu_id, context_menu_id=@menu_id,
                menu_name=IF(id=@srm_org,'组织与周期','业务开关'), sort=IF(id=@srm_org,1,2)
WHERE id IN (@srm_org,@srm_switch) AND parent_id=@srm_rules AND context_menu_id=@srm_rules AND deleted=0;
SET @srm_moved = ROW_COUNT();
SET @srm_settings_verified = (SELECT 1 UNION ALL SELECT 0 WHERE
    @srm_settings_gate<>1 OR @srm_renamed<>1 OR @srm_moved<>2);
COMMIT;
