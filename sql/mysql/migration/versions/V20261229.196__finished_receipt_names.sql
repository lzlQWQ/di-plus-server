-- V20261229.196。依赖 V20261228.08、.42 及 V20261229.92、.194 的菜单和操作。
-- 暂停菜单和授权写入，先运行 checks/成品入库单_名称核对.sql。同一连接执行，出错立即停止并回滚。
-- 仅改两个显示名称，不重建节点，不改路径、权限码、历史单据和授权。
START TRANSACTION;
SET @receipt_ready = 0;
SET @receipt_page = (
    SELECT m.id FROM menu m JOIN menu p ON p.id=m.parent_id
    WHERE p.menu_no='FINISHED_IN_ROOT' AND p.menu_type=1 AND p.deleted=0
      AND p.disabled_flag=0 AND p.visible_flag=1
      AND m.menu_no='STOCK_SELFIN' AND m.menu_type=2 AND m.menu_name='自制成品入库单'
      AND m.path='/business/stock/selfin/list' AND m.component='/business/stock/selfin/list.vue'
      AND m.deleted=0 AND m.disabled_flag=0 AND m.visible_flag=1
    FOR UPDATE
);
SET @receipt_action = (
    SELECT a.id FROM menu a JOIN menu p ON p.id=a.parent_id AND p.id=a.context_menu_id
    WHERE p.menu_no='STOCK_TRANSPORT' AND p.menu_type=2 AND p.deleted=0
      AND p.disabled_flag=0 AND p.visible_flag=1
      AND p.path='/business/stock/transport/list' AND p.component='/business/stock/transport/list.vue'
      AND a.menu_type=3 AND a.menu_name='转自制入库' AND a.perms_type=1
      AND a.api_perms='stock:transport:convert' AND a.web_perms=a.api_perms
      AND a.deleted=0 AND a.disabled_flag=0 AND a.visible_flag=1
    FOR UPDATE
);
-- 标量子查询在冲突时返回多行并报错。旧名不符、重放、同级重名或入口不唯一均拒绝写入。
SET @receipt_ready = (SELECT 1 UNION ALL SELECT 0 WHERE
    @receipt_page IS NULL OR @receipt_action IS NULL
    OR EXISTS (
        SELECT 1 FROM menu m JOIN menu other ON other.parent_id=m.parent_id AND other.id<>m.id
        WHERE other.deleted=0 AND (
            (m.id=@receipt_page AND TRIM(other.menu_name) IN ('自制成品入库单','成品入库单'))
            OR (m.id=@receipt_action AND TRIM(other.menu_name) IN ('转自制入库','转成品入库'))
        )
    )
    OR EXISTS (
        SELECT 1 FROM menu WHERE deleted=0 AND id<>@receipt_page
          AND (menu_no='STOCK_SELFIN' OR path='/business/stock/selfin/list' OR component='/business/stock/selfin/list.vue')
    )
    OR EXISTS (
        SELECT 1 FROM menu WHERE deleted=0 AND id<>@receipt_action
          AND CONCAT_WS(',',api_perms,web_perms) REGEXP '(^|,)[[:space:]]*stock:transport:convert[[:space:]]*(,|$)'
    ));
UPDATE menu
SET menu_name=CASE WHEN id=@receipt_page THEN '成品入库单' ELSE '转成品入库' END
WHERE @receipt_ready=1 AND deleted=0 AND (
    (id=@receipt_page AND menu_name='自制成品入库单')
    OR (id=@receipt_action AND menu_name='转自制入库')
);
SET @receipt_changed = ROW_COUNT();
SET @receipt_checked = (SELECT 1 UNION ALL SELECT 0 WHERE @receipt_changed<>2);
COMMIT;
