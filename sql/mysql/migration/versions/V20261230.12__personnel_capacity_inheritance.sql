-- 依赖 V20261229.42、V20261229.77 和 V20261229.92。停写并备份两张业务表与菜单授权后执行一次。
-- 旧日人力没有保存工时来源，历史全部保留手工工时。显式清空每人工时才重新继承。
ALTER TABLE personnel_capacity
    ADD COLUMN inherit_hours tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否继承班组标准工时' AFTER hours,
    ADD CONSTRAINT chk_personnel_capacity_inherit_hours CHECK (inherit_hours IN (0, 1));
-- inherit_hours 取值 0 表示手工固定，1 表示继承班组标准工时。

-- 仅在按班组日人力刷新时绑定来源。手工修改后解除关联，既有手工产能保持不变。
ALTER TABLE supply_schedule_capacity
    ADD COLUMN source_capacity_id bigint(20) unsigned DEFAULT NULL COMMENT '来源班组日人力，手工配置为空' AFTER minutes_per_piece,
    ADD UNIQUE KEY uk_schedule_capacity_source (source_capacity_id),
    ADD CONSTRAINT chk_schedule_capacity_source CHECK (source_capacity_id IS NULL OR workers IS NOT NULL);

-- 两项菜单在同一连接执行，严格模式，遇错立即停止并回滚。只登记操作，不授予角色、个人、字段或应用权限。
-- 两条 ALTER 隐式提交，已完成结构变更时不可重跑，应单独复核后续菜单事务。
START TRANSACTION;
-- 班组日人力。校验入口、查询操作、同名同序及复合权限，拒绝历史孤儿授权。
SET @m_personnel_capacity = (
    SELECT p.id FROM menu p JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    WHERE p.menu_no='PERSONNEL_CAPACITY' AND p.menu_type=2 AND p.deleted=0 AND p.visible_flag=1 AND p.disabled_flag=0
      AND p.path='/business/personnel/capacity/list' AND p.component='/business/personnel/capacity/list.vue'
      AND q.menu_type=3 AND q.perms_type=1 AND q.deleted=0 AND q.visible_flag=1 AND q.disabled_flag=0
      AND q.api_perms='personnel:capacity:query' AND q.web_perms=q.api_perms
    FOR UPDATE
);
SET @personnel_capacity_action = (
    SELECT id FROM menu
    WHERE parent_id=@m_personnel_capacity AND context_menu_id=@m_personnel_capacity
      AND menu_type=3 AND perms_type=1 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
      AND menu_name='应用标准工时' AND sort=4 AND api_perms='personnel:capacity:applyStandards' AND web_perms=api_perms
    FOR UPDATE
);
SET @menu_id = (SELECT id+1 FROM menu ORDER BY id DESC LIMIT 1 FOR UPDATE);
SET @personnel_capacity_guard = (
    SELECT 1 UNION ALL SELECT 0 WHERE NOT (
        @m_personnel_capacity IS NOT NULL AND @menu_id IS NOT NULL
        AND NOT EXISTS (
            SELECT 1 FROM menu WHERE (@personnel_capacity_action IS NULL OR id<>@personnel_capacity_action)
              AND ((parent_id=@m_personnel_capacity AND (sort=4 OR menu_name='应用标准工时'))
                OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*personnel:capacity:applyStandards[[:space:]]*(,|$)')
        )
        AND (@personnel_capacity_action IS NOT NULL OR (
            NOT EXISTS (SELECT 1 FROM menu WHERE parent_id=@menu_id OR context_menu_id=@menu_id)
            AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id=@menu_id)
            AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id=@menu_id)
            AND NOT EXISTS (SELECT 1 FROM open_endpoint WHERE route IN (
                'GET /admin/business/personnel/capacities/standards','GET /openapi/business/personnel/capacities/standards',
                'PUT /admin/business/personnel/capacities/standards','PUT /openapi/business/personnel/capacities/standards'))
        ))
    )
);
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','应用标准工时',3,@m_personnel_capacity,4,'personnel:capacity:applyStandards','personnel:capacity:applyStandards',@m_personnel_capacity,1,1,1
WHERE @personnel_capacity_guard=1 AND @personnel_capacity_action IS NULL;

-- 生产排产。校验入口、查询操作、同名同序及复合权限，拒绝历史孤儿授权。
SET @m_supply_schedule = (
    SELECT p.id FROM menu p JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    WHERE p.menu_no='SUPPLY_SCHEDULE' AND p.menu_type=2 AND p.deleted=0 AND p.visible_flag=1 AND p.disabled_flag=0
      AND p.path='/business/supply/schedule/list' AND p.component='/business/supply/schedule/list.vue'
      AND q.menu_type=3 AND q.perms_type=1 AND q.deleted=0 AND q.visible_flag=1 AND q.disabled_flag=0
      AND q.api_perms='supply:schedule:query' AND q.web_perms=q.api_perms
    FOR UPDATE
);
SET @supply_schedule_action = (
    SELECT id FROM menu
    WHERE parent_id=@m_supply_schedule AND context_menu_id=@m_supply_schedule
      AND menu_type=3 AND perms_type=1 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
      AND menu_name='按班组刷新产线工时' AND sort=56 AND api_perms='supply:schedule:refreshTeam' AND web_perms=api_perms
    FOR UPDATE
);
SET @menu_id = (SELECT id+1 FROM menu ORDER BY id DESC LIMIT 1 FOR UPDATE);
SET @supply_schedule_guard = (
    SELECT 1 UNION ALL SELECT 0 WHERE NOT (
        @m_supply_schedule IS NOT NULL AND @menu_id IS NOT NULL
        AND NOT EXISTS (
            SELECT 1 FROM menu WHERE (@supply_schedule_action IS NULL OR id<>@supply_schedule_action)
              AND ((parent_id=@m_supply_schedule AND (sort=56 OR menu_name='按班组刷新产线工时'))
                OR CONCAT_WS(',',web_perms,api_perms) REGEXP '(^|,)[[:space:]]*supply:schedule:refreshTeam[[:space:]]*(,|$)')
        )
        AND (@supply_schedule_action IS NOT NULL OR (
            NOT EXISTS (SELECT 1 FROM menu WHERE parent_id=@menu_id OR context_menu_id=@menu_id)
            AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id=@menu_id)
            AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id=@menu_id)
            AND NOT EXISTS (SELECT 1 FROM open_endpoint WHERE route IN (
                'GET /admin/production/schedule/workloads/personnel','GET /openapi/production/schedule/workloads/personnel',
                'PUT /admin/production/schedule/workloads/personnel','PUT /openapi/production/schedule/workloads/personnel'))
        ))
    )
);
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','按班组刷新产线工时',3,@m_supply_schedule,56,'supply:schedule:refreshTeam','supply:schedule:refreshTeam',@m_supply_schedule,1,1,1
WHERE @supply_schedule_guard=1 AND @supply_schedule_action IS NULL;
COMMIT;
