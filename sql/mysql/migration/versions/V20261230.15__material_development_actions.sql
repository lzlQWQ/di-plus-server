-- V20261230.15 依赖 V20261229.92 的面料开发单菜单及 V20261230.14 的两张开发明细表。
-- 本次仅新增七个操作。字段由业务模型登记，不写角色、人员、字段权限或开放应用授权。
-- 停写并备份，在同一严格模式连接执行。任一错误立即停止并回滚，禁止跳过预检单独执行后续语句。
START TRANSACTION;
SET @m09_guard = 0;
-- 查询功能与页面必须只有一组有效匹配，避免把按钮挂到同名、禁用或外部页面。
SET @m_material_development = (
    SELECT p.id FROM menu p JOIN menu q ON q.parent_id=p.id AND q.context_menu_id=p.id
    WHERE p.menu_no='MATERIAL_DEVELOPMENT' AND p.menu_type=2 AND p.deleted=0 AND p.visible_flag=1 AND p.disabled_flag=0
      AND p.path='/business/material/development/list' AND p.component='/business/material/development/list.vue'
      AND q.menu_type=3 AND q.perms_type=1 AND q.deleted=0 AND q.visible_flag=1 AND q.disabled_flag=0
      AND q.api_perms='material:development:query' AND q.web_perms=q.api_perms
    FOR UPDATE
);
-- 同一功能只接受全部不存在或七项均完整匹配。重名、跨页面、缺项、重复权限不在这里修复。
SET @m09_action_10 = (
    SELECT id FROM menu
    WHERE parent_id=@m_material_development AND context_menu_id=@m_material_development
      AND menu_type=3 AND perms_type=1 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
      AND menu_no='' AND menu_name='新建临时面料' AND sort=10
      AND api_perms='material:development:temporary' AND web_perms=api_perms
    FOR UPDATE
);
SET @m09_action_11 = (
    SELECT id FROM menu
    WHERE parent_id=@m_material_development AND context_menu_id=@m_material_development
      AND menu_type=3 AND perms_type=1 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
      AND menu_no='' AND menu_name='明细审批' AND sort=11
      AND api_perms='material:development:lineApprove' AND web_perms=api_perms
    FOR UPDATE
);
SET @m09_action_12 = (
    SELECT id FROM menu
    WHERE parent_id=@m_material_development AND context_menu_id=@m_material_development
      AND menu_type=3 AND perms_type=1 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
      AND menu_no='' AND menu_name='明细驳回' AND sort=12
      AND api_perms='material:development:lineReject' AND web_perms=api_perms
    FOR UPDATE
);
SET @m09_action_13 = (
    SELECT id FROM menu
    WHERE parent_id=@m_material_development AND context_menu_id=@m_material_development
      AND menu_type=3 AND perms_type=1 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
      AND menu_no='' AND menu_name='正式建档' AND sort=13
      AND api_perms='material:development:archive' AND web_perms=api_perms
    FOR UPDATE
);
SET @m09_action_14 = (
    SELECT id FROM menu
    WHERE parent_id=@m_material_development AND context_menu_id=@m_material_development
      AND menu_type=3 AND perms_type=1 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
      AND menu_no='' AND menu_name='明细动态列导入预览' AND sort=14
      AND api_perms='material:development:import' AND web_perms=api_perms
    FOR UPDATE
);
SET @m09_action_15 = (
    SELECT id FROM menu
    WHERE parent_id=@m_material_development AND context_menu_id=@m_material_development
      AND menu_type=3 AND perms_type=1 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
      AND menu_no='' AND menu_name='修改临时面料' AND sort=15
      AND api_perms='material:development:temporaryEdit' AND web_perms=api_perms
    FOR UPDATE
);
SET @m09_action_205 = (
    SELECT id FROM menu
    WHERE parent_id=@m_material_development AND context_menu_id=@m_material_development
      AND menu_type=3 AND perms_type=1 AND deleted=0 AND visible_flag=1 AND disabled_flag=0
      AND menu_no='' AND menu_name='明细列管理' AND sort=205
      AND api_perms='design:materialDevelopment:rows' AND web_perms=api_perms
    FOR UPDATE
);
SET @m09_found = (@m09_action_10 IS NOT NULL)
    + (@m09_action_11 IS NOT NULL)
    + (@m09_action_12 IS NOT NULL)
    + (@m09_action_13 IS NOT NULL)
    + (@m09_action_14 IS NOT NULL)
    + (@m09_action_15 IS NOT NULL)
    + (@m09_action_205 IS NOT NULL);
-- 主键尾部锁包括历史记录，防止两个升级进程分配相同的按钮编号。
SET @menu_id = (SELECT id FROM menu ORDER BY id DESC LIMIT 1 FOR UPDATE);
SET @m09_guard = (
    SELECT 1 UNION ALL SELECT 0 WHERE NOT (
        @m_material_development IS NOT NULL AND @menu_id IS NOT NULL AND @m09_found IN (0,7)
        AND (SELECT COUNT(*) FROM menu WHERE menu_no='MATERIAL_DEVELOPMENT' AND deleted=0)=1
        AND (SELECT COUNT(*) FROM menu
            WHERE (parent_id=@m_material_development AND (sort IN (10,11,12,13,14,15,205)
                   OR menu_name IN ('新建临时面料','明细审批','明细驳回','正式建档','明细动态列导入预览','修改临时面料','明细列管理')))
               OR CONCAT_WS(',',web_perms,api_perms) REGEXP
                 '(^|,)[[:space:]]*(material:development:temporary|material:development:lineApprove|material:development:lineReject|material:development:archive|material:development:import|material:development:temporaryEdit|design:materialDevelopment:rows)[[:space:]]*(,|$)'
        )=@m09_found
        AND (@m09_found=7 OR (
            NOT EXISTS (SELECT 1 FROM menu WHERE parent_id BETWEEN @menu_id+1 AND @menu_id+7
                    OR context_menu_id BETWEEN @menu_id+1 AND @menu_id+7)
            AND NOT EXISTS (SELECT 1 FROM role_menu WHERE menu_id BETWEEN @menu_id+1 AND @menu_id+7)
            AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE menu_id BETWEEN @menu_id+1 AND @menu_id+7)
            AND NOT EXISTS (SELECT 1 FROM role_field_permission WHERE deleted=0
                AND ((resource_code='materialDevelopment' AND field_code IN
                    ('lines','temporaryCode','qualityState','colorState','priceState','archived'))
                  OR (resource_code='materialDevelopmentCreate' AND field_code='lines')))
            AND NOT EXISTS (SELECT 1 FROM user_direct_permission WHERE deleted=0
                AND ((resource_code='materialDevelopment' AND field_code IN
                    ('lines','temporaryCode','qualityState','colorState','priceState','archived'))
                  OR (resource_code='materialDevelopmentCreate' AND field_code='lines')))
            AND NOT EXISTS (SELECT 1 FROM open_endpoint WHERE route IN (
                'GET /admin/material/development/sources/{id}',
                'GET /admin/material/development/temporaries/{id}',
                'GET /admin/material/development/temporaries/page',
                'POST /admin/material/development/temporaries',
                'PUT /admin/material/development/temporaries',
                'PUT /admin/material/development/lines/approvals',
                'PUT /admin/material/development/lines/rejections',
                'PUT /admin/material/development/lines/archives',
                'GET /admin/material/development/{id}/row-fields/export',
                'POST /admin/material/development/{id}/row-fields/import',
                'GET /openapi/material/development/sources/{id}',
                'GET /openapi/material/development/temporaries/{id}',
                'GET /openapi/material/development/temporaries/page',
                'POST /openapi/material/development/temporaries',
                'PUT /openapi/material/development/temporaries',
                'PUT /openapi/material/development/lines/approvals',
                'PUT /openapi/material/development/lines/rejections',
                'PUT /openapi/material/development/lines/archives',
                'GET /openapi/material/development/{id}/row-fields/export',
                'POST /openapi/material/development/{id}/row-fields/import'
            ))
        ))
    )
);
-- 校验失败由单值子查询拒绝。已完整安装时以下语句不写入任何行。
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','新建临时面料',3,@m_material_development,10,'material:development:temporary','material:development:temporary',@m_material_development,1,1,1
WHERE @m09_guard=1 AND @m09_found=0;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','明细审批',3,@m_material_development,11,'material:development:lineApprove','material:development:lineApprove',@m_material_development,1,1,1
WHERE @m09_guard=1 AND @m09_found=0;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','明细驳回',3,@m_material_development,12,'material:development:lineReject','material:development:lineReject',@m_material_development,1,1,1
WHERE @m09_guard=1 AND @m09_found=0;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','正式建档',3,@m_material_development,13,'material:development:archive','material:development:archive',@m_material_development,1,1,1
WHERE @m09_guard=1 AND @m09_found=0;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','明细动态列导入预览',3,@m_material_development,14,'material:development:import','material:development:import',@m_material_development,1,1,1
WHERE @m09_guard=1 AND @m09_found=0;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','修改临时面料',3,@m_material_development,15,'material:development:temporaryEdit','material:development:temporaryEdit',@m_material_development,1,1,1
WHERE @m09_guard=1 AND @m09_found=0;
SET @menu_id = @menu_id + 1;
INSERT INTO menu(id,menu_no,menu_name,menu_type,parent_id,sort,api_perms,web_perms,context_menu_id,perms_type,create_by,update_by)
SELECT @menu_id,'','明细列管理',3,@m_material_development,205,'design:materialDevelopment:rows','design:materialDevelopment:rows',@m_material_development,1,1,1
WHERE @m09_guard=1 AND @m09_found=0;
COMMIT;
