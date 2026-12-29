-- 依赖 V20261229.92。托盘档案不提供 Webhook，停用并隐藏误登记的操作，保留主键和历史记录。
-- 先停写备份并运行 checks/业务权限补遗_核对.sql。在同一连接执行，任一句异常立即停止并回滚。
-- 新增公司配置权限仅核对原授权残留。此脚本不写角色、个人、公司配置或开放应用授权。
-- 仅修正 .92 初始菜单模板的两个状态位，沿用原初始化的更新人和更新时间。
START TRANSACTION;

SET @pallet_page = (
    SELECT p.id FROM menu p JOIN menu g ON p.parent_id=g.id
    WHERE g.menu_no='BASIC_ROOT' AND g.menu_type=1 AND g.deleted=0
      AND p.menu_no='BASIC_PALLET' AND p.menu_type=2 AND p.deleted=0
      AND p.path='/business/basic/pallet/list' AND p.component='/business/basic/pallet/list.vue'
);
SET @pallet_hook = (
    SELECT id FROM menu
    WHERE parent_id=@pallet_page AND context_menu_id=@pallet_page AND menu_type=3 AND perms_type=1
      AND menu_no='' AND menu_name='调用 Webhook' AND sort=208
      AND api_perms='design:basicPallet:webhook' AND web_perms=api_perms
      AND deleted=0 AND visible_flag=1 AND disabled_flag=0
);

-- 缺页、重放、同名同位、重复操作或发现残留授权时，标量子查询返回多行阻止执行。
SET @pallet_ready = (
    SELECT @pallet_hook IS NOT NULL
      AND (SELECT COUNT(*) FROM menu WHERE menu_no='BASIC_PALLET' AND deleted=0)=1
      AND (SELECT COUNT(*) FROM menu WHERE id<>@pallet_hook AND (
             (parent_id=@pallet_page AND deleted=0 AND (sort=208 OR menu_name='调用 Webhook'))
             OR CONCAT_WS(',',api_perms,web_perms) REGEXP '(^|,)[[:space:]]*design:basicPallet:webhook[[:space:]]*(,|$)'))=0
      AND NOT EXISTS (SELECT 1 FROM menu WHERE parent_id=@pallet_hook OR context_menu_id=@pallet_hook)
      AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id=@pallet_hook)
      AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id=@pallet_hook)
      AND NOT EXISTS (SELECT 1 FROM role_field_permission WHERE deleted=0 AND resource_code='automation'
                       AND field_code='ext_accountCheckAutoWmsOutVoucher')
      AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE deleted=0 AND resource_code='automation'
                       AND field_code='ext_accountCheckAutoWmsOutVoucher')
      AND NOT EXISTS (SELECT 1 FROM open_endpoint WHERE route IN
                       ('POST /openapi/pageFields/basicPallet/webhook-events','POST /admin/pageFields/basicPallet/webhook-events'))
);
SET @pallet_gate = (SELECT 1 UNION ALL SELECT 0 WHERE COALESCE(@pallet_ready,0)<>1);

UPDATE menu SET visible_flag=0, disabled_flag=1
WHERE @pallet_ready=1 AND @pallet_gate=1 AND id=@pallet_hook
  AND parent_id=@pallet_page AND context_menu_id=@pallet_page AND menu_type=3 AND perms_type=1
  AND menu_no='' AND menu_name='调用 Webhook' AND sort=208
  AND api_perms='design:basicPallet:webhook' AND web_perms=api_perms
  AND deleted=0 AND visible_flag=1 AND disabled_flag=0;
SET @pallet_changed = ROW_COUNT();
SET @pallet_verified = (SELECT 1 UNION ALL SELECT 0 WHERE
    @pallet_changed<>1 OR NOT EXISTS (
        SELECT 1 FROM menu WHERE id=@pallet_hook AND parent_id=@pallet_page AND context_menu_id=@pallet_page
          AND menu_type=3 AND perms_type=1 AND menu_no='' AND menu_name='调用 Webhook' AND sort=208
          AND api_perms='design:basicPallet:webhook' AND web_perms=api_perms
          AND deleted=0 AND visible_flag=0 AND disabled_flag=1
    ));
COMMIT;
