-- 排产档案系统管理员（ADMIN）合并授权增量（MySQL 8）。作者：lzl
-- 前置版本：V20261228.19（依赖排产档案三页菜单、布局及既有加工厂、生产订单、来源档案菜单）。
-- 说明：
--   1. 按有效角色编码 role_code = 'ADMIN' AND deleted = 0 唯一定位角色（不按角色名匹配）；
--      缺失或不唯一立即报错回滚，不修改任何账号的 administrator_flag。
--   2. 合并授予 role_menu、role_data_scope（101、403、801、802、803 均为 view_type=10 全部）与
--      role_field_permission（含三档主从静态目录、加工厂/生产订单联动、来源档案查看权及已发布动态字段）：
--      - 按业务键恢复已撤销项，升级本次域内较窄数据范围至 10，清理本次域重复有效项；
--      - 跳过已满足目标的授权（不改更新时间），绝不修改无关域、其他角色、个人直接授权或开放应用。
--   3. 必须在停写及暂停授权变更窗口内执行。脚本在角色排他锁内记录实际差异与全部有效受影响账号；
--      提交后若 total_changes > 0，须由具备全员用户范围及 system:user:disabled 权限的人员逐账号调用
--      DELETE /admin/user/sessions（自身最后处理）注销终端并清缓存；回滚或无差异时严禁注销会话。

DROP PROCEDURE IF EXISTS di_plus_aps_admin_grant_20261228_20;
DELIMITER $$
CREATE PROCEDURE di_plus_aps_admin_grant_20261228_20()
BEGIN
    DECLARE v_role_count INT DEFAULT 0;
    DECLARE v_role_id BIGINT UNSIGNED DEFAULT NULL;
    DECLARE v_expected_menus INT DEFAULT 0;
    DECLARE v_matched_menus INT DEFAULT 0;
    DECLARE v_dup_menus INT DEFAULT 0;
    DECLARE v_lock_cnt INT DEFAULT 0;
    DECLARE v_next_id BIGINT UNSIGNED DEFAULT 0;
    DECLARE v_diff_count INT DEFAULT 0;
    DECLARE v_menu_changes INT DEFAULT 0;
    DECLARE v_scope_changes INT DEFAULT 0;
    DECLARE v_field_changes INT DEFAULT 0;
    DECLARE v_affected_cnt INT DEFAULT 0;
    DECLARE v_now DATETIME DEFAULT CURRENT_TIMESTAMP;

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        DROP TEMPORARY TABLE IF EXISTS
            tmp_aps_menu_keys, tmp_aps_target_menus, tmp_aps_rm_keep, tmp_aps_rm_dups,
            tmp_aps_rm_restore, tmp_aps_rm_insert,
            tmp_aps_target_scopes, tmp_aps_ds_keep, tmp_aps_ds_dups, tmp_aps_ds_upgrade,
            tmp_aps_ds_restore, tmp_aps_ds_insert,
            tmp_aps_target_fields, tmp_aps_fp_restore, tmp_aps_fp_insert,
            tmp_aps_grant_diff, tmp_aps_affected_users;
        RESIGNAL;
    END;

    DROP TEMPORARY TABLE IF EXISTS
        tmp_aps_menu_keys, tmp_aps_target_menus, tmp_aps_rm_keep, tmp_aps_rm_dups,
        tmp_aps_rm_restore, tmp_aps_rm_insert,
        tmp_aps_target_scopes, tmp_aps_ds_keep, tmp_aps_ds_dups, tmp_aps_ds_upgrade,
        tmp_aps_ds_restore, tmp_aps_ds_insert,
        tmp_aps_target_fields, tmp_aps_fp_restore, tmp_aps_fp_insert,
        tmp_aps_grant_diff, tmp_aps_affected_users;

    CREATE TEMPORARY TABLE tmp_aps_menu_keys (
        match_kind VARCHAR(16) NOT NULL,
        match_value VARCHAR(128) NOT NULL,
        PRIMARY KEY (match_kind, match_value)
    ) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;

    CREATE TEMPORARY TABLE tmp_aps_target_menus (
        menu_id BIGINT UNSIGNED PRIMARY KEY,
        menu_key VARCHAR(160) NOT NULL
    ) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;

    CREATE TEMPORARY TABLE tmp_aps_rm_keep (
        menu_id BIGINT UNSIGNED PRIMARY KEY,
        keep_id BIGINT UNSIGNED NOT NULL
    );

    CREATE TEMPORARY TABLE tmp_aps_rm_dups (
        id BIGINT UNSIGNED PRIMARY KEY,
        menu_id BIGINT UNSIGNED NOT NULL,
        menu_key VARCHAR(160) NOT NULL
    ) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;

    CREATE TEMPORARY TABLE tmp_aps_rm_restore (
        restore_id BIGINT UNSIGNED PRIMARY KEY,
        menu_id BIGINT UNSIGNED NOT NULL,
        menu_key VARCHAR(160) NOT NULL
    ) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;

    CREATE TEMPORARY TABLE tmp_aps_rm_insert (
        seq INT UNSIGNED PRIMARY KEY,
        menu_id BIGINT UNSIGNED NOT NULL,
        menu_key VARCHAR(160) NOT NULL
    ) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;

    CREATE TEMPORARY TABLE tmp_aps_target_scopes (
        data_scope_type INT UNSIGNED PRIMARY KEY,
        scope_label VARCHAR(64) NOT NULL
    ) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;

    CREATE TEMPORARY TABLE tmp_aps_ds_keep (
        data_scope_type INT UNSIGNED PRIMARY KEY,
        keep_id BIGINT UNSIGNED NOT NULL
    );

    CREATE TEMPORARY TABLE tmp_aps_ds_dups (
        id BIGINT UNSIGNED PRIMARY KEY,
        data_scope_type INT UNSIGNED NOT NULL,
        view_type INT UNSIGNED NOT NULL
    );

    CREATE TEMPORARY TABLE tmp_aps_ds_upgrade (
        id BIGINT UNSIGNED PRIMARY KEY,
        data_scope_type INT UNSIGNED NOT NULL,
        old_view_type INT UNSIGNED NOT NULL,
        old_dept_cnt INT NOT NULL
    );

    CREATE TEMPORARY TABLE tmp_aps_ds_restore (
        restore_id BIGINT UNSIGNED PRIMARY KEY,
        data_scope_type INT UNSIGNED NOT NULL,
        old_view_type INT UNSIGNED NOT NULL
    );

    CREATE TEMPORARY TABLE tmp_aps_ds_insert (
        seq INT UNSIGNED PRIMARY KEY,
        data_scope_type INT UNSIGNED NOT NULL
    );

    CREATE TEMPORARY TABLE tmp_aps_target_fields (
        resource_code VARCHAR(64) NOT NULL,
        field_code VARCHAR(64) NOT NULL,
        action_type TINYINT UNSIGNED NOT NULL,
        PRIMARY KEY (resource_code, field_code, action_type)
    ) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;

    CREATE TEMPORARY TABLE tmp_aps_fp_restore (
        id BIGINT UNSIGNED PRIMARY KEY,
        resource_code VARCHAR(64) NOT NULL,
        field_code VARCHAR(64) NOT NULL,
        action_type TINYINT UNSIGNED NOT NULL
    ) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;

    CREATE TEMPORARY TABLE tmp_aps_fp_insert (
        seq INT UNSIGNED PRIMARY KEY,
        resource_code VARCHAR(64) NOT NULL,
        field_code VARCHAR(64) NOT NULL,
        action_type TINYINT UNSIGNED NOT NULL
    ) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;

    CREATE TEMPORARY TABLE tmp_aps_grant_diff (
        diff_id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
        grant_table VARCHAR(32) NOT NULL,
        action VARCHAR(16) NOT NULL,
        business_key VARCHAR(200) NOT NULL,
        before_state VARCHAR(120) NOT NULL,
        after_state VARCHAR(120) NOT NULL
    ) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;

    CREATE TEMPORARY TABLE tmp_aps_affected_users (
        user_id BIGINT UNSIGNED PRIMARY KEY,
        username VARCHAR(100) NOT NULL,
        real_name VARCHAR(100) DEFAULT NULL,
        disabled_flag TINYINT UNSIGNED NOT NULL,
        administrator_flag TINYINT UNSIGNED NOT NULL
    ) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;

    START TRANSACTION;

    -- 1. 按有效角色编码精确唯一定位并锁定 ADMIN 角色（拒绝按角色名匹配或缺失/不唯一）
    SELECT COUNT(*) INTO v_role_count
    FROM role
    WHERE role_code = 'ADMIN' AND deleted = 0;

    IF v_role_count <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Active role with role_code=ADMIN is missing or not unique';
    END IF;

    SELECT id INTO v_role_id
    FROM role
    WHERE role_code = 'ADMIN' AND deleted = 0
    FOR UPDATE;

    -- ============================================================
    -- 2. 构造并核验 role_menu 目标清单（目录路径 + 三页全操作 + 工厂/订单联动 + 上游来源查询权）
    -- ============================================================
    INSERT INTO tmp_aps_menu_keys (match_kind, match_value) VALUES
        -- 必需目录路径与页面（menu_no）
        ('DIR', 'ARCHIVE_ROOT'),
        ('DIR', 'ARCHIVE_APS_ROOT'),
        ('DIR', 'PARTNER_ROOT'),
        ('DIR', 'ORDER_ROOT'),
        ('PAGE', 'APS_NODE'),
        ('PAGE', 'APS_WORKFLOW'),
        ('PAGE', 'APS_PERIOD'),
        ('PAGE', 'PARTNER_FACTORY'),
        ('PAGE', 'PRODUCTION_ORDER'),
        -- 生产节点全部操作点（6 业务 + 8 设计/Webhook）
        ('PERM', 'aps:node:query'),
        ('PERM', 'aps:node:add'),
        ('PERM', 'aps:node:update'),
        ('PERM', 'aps:node:delete'),
        ('PERM', 'aps:node:sort'),
        ('PERM', 'aps:node:export'),
        ('PERM', 'design:apsNode:edit'),
        ('PERM', 'design:apsNode:fields'),
        ('PERM', 'design:apsNode:layout'),
        ('PERM', 'design:apsNode:required'),
        ('PERM', 'design:apsNode:buttons'),
        ('PERM', 'design:apsNode:remove'),
        ('PERM', 'design:apsNode:publish'),
        ('PERM', 'design:apsNode:webhook'),
        -- 生产流程全部操作点（17 业务 + 9 设计/Webhook）
        ('PERM', 'aps:workflow:query'),
        ('PERM', 'aps:workflow:add'),
        ('PERM', 'aps:workflow:update'),
        ('PERM', 'aps:workflow:delete'),
        ('PERM', 'aps:workflow:export'),
        ('PERM', 'aps:workflow:import'),
        ('PERM', 'aps:workflow:rowAdd'),
        ('PERM', 'aps:workflow:rowUpdate'),
        ('PERM', 'aps:workflow:rowDelete'),
        ('PERM', 'aps:workflow:rowSort'),
        ('PERM', 'aps:workflow:childAdd'),
        ('PERM', 'aps:workflow:childUpdate'),
        ('PERM', 'aps:workflow:childDelete'),
        ('PERM', 'aps:workflow:calcAdd'),
        ('PERM', 'aps:workflow:calcUpdate'),
        ('PERM', 'aps:workflow:calcDelete'),
        ('PERM', 'aps:workflow:calcDefault'),
        ('PERM', 'design:apsWorkflow:edit'),
        ('PERM', 'design:apsWorkflow:fields'),
        ('PERM', 'design:apsWorkflow:layout'),
        ('PERM', 'design:apsWorkflow:required'),
        ('PERM', 'design:apsWorkflow:buttons'),
        ('PERM', 'design:apsWorkflow:rows'),
        ('PERM', 'design:apsWorkflow:remove'),
        ('PERM', 'design:apsWorkflow:publish'),
        ('PERM', 'design:apsWorkflow:webhook'),
        -- 生产周期全部操作点（10 业务 + 9 设计/Webhook）
        ('PERM', 'aps:period:query'),
        ('PERM', 'aps:period:add'),
        ('PERM', 'aps:period:update'),
        ('PERM', 'aps:period:delete'),
        ('PERM', 'aps:period:enable'),
        ('PERM', 'aps:period:disable'),
        ('PERM', 'aps:period:rowUpdate'),
        ('PERM', 'aps:period:childUpdate'),
        ('PERM', 'aps:period:export'),
        ('PERM', 'aps:period:import'),
        ('PERM', 'design:apsPeriod:edit'),
        ('PERM', 'design:apsPeriod:fields'),
        ('PERM', 'design:apsPeriod:layout'),
        ('PERM', 'design:apsPeriod:required'),
        ('PERM', 'design:apsPeriod:buttons'),
        ('PERM', 'design:apsPeriod:rows'),
        ('PERM', 'design:apsPeriod:remove'),
        ('PERM', 'design:apsPeriod:publish'),
        ('PERM', 'design:apsPeriod:webhook'),
        -- 加工厂联动所需操作点
        ('PERM', 'partner:factory:query'),
        ('PERM', 'partner:factory:detail'),
        ('PERM', 'partner:factory:create'),
        ('PERM', 'partner:factory:update'),
        ('PERM', 'partner:factory:export'),
        -- 生产订单联动所需操作点
        ('PERM', 'order:productionorder:query'),
        ('PERM', 'order:productionorder:add'),
        ('PERM', 'order:productionorder:update'),
        ('PERM', 'order:productionorder:import'),
        ('PERM', 'order:productionorder:export'),
        ('PERM', 'order:productionorder:apsSelect'),
        ('PERM', 'order:productionorder:milestonePreview'),
        -- 上游来源档案及支撑查询权（支持节点、流程、周期下拉与列设置）
        ('PERM', 'process:group:query'),
        ('PERM', 'process:operation:query'),
        ('PERM', 'process:outsource:query'),
        ('PERM', 'material:category:query'),
        ('PERM', 'product:category:query'),
        ('PERM', 'system:department:query'),
        ('PERM', 'support:dict:query'),
        ('PERM', 'support:tableColumn:query'),
        ('PERM', 'support:tableColumn:update'),
        ('PERM', 'support:tableColumn:delete');

    SELECT COUNT(*) INTO v_expected_menus FROM tmp_aps_menu_keys;

    -- 核验每个目标菜单/操作点在 menu 表中恰有一条未删除且启用的记录
    SELECT COUNT(*) INTO v_dup_menus
    FROM (
        SELECT k.match_kind, k.match_value
        FROM tmp_aps_menu_keys k
        JOIN menu m ON m.deleted = 0 AND m.disabled_flag = 0 AND (
            (k.match_kind = 'DIR'  AND m.menu_type = 1 AND m.menu_no = k.match_value)
            OR (k.match_kind = 'PAGE' AND m.menu_type = 2 AND m.menu_no = k.match_value)
            OR (k.match_kind = 'PERM' AND m.menu_type = 3 AND m.api_perms = k.match_value AND m.web_perms = k.match_value)
        )
        GROUP BY k.match_kind, k.match_value
        HAVING COUNT(*) <> 1
    ) dup_check;

    IF v_dup_menus > 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Duplicate active menu or permission entries detected for APS target keys';
    END IF;

    INSERT INTO tmp_aps_target_menus (menu_id, menu_key)
    SELECT m.id, CONCAT(k.match_kind, ':', k.match_value)
    FROM tmp_aps_menu_keys k
    JOIN menu m ON m.deleted = 0 AND m.disabled_flag = 0 AND (
        (k.match_kind = 'DIR'  AND m.menu_type = 1 AND m.menu_no = k.match_value)
        OR (k.match_kind = 'PAGE' AND m.menu_type = 2 AND m.menu_no = k.match_value)
        OR (k.match_kind = 'PERM' AND m.menu_type = 3 AND m.api_perms = k.match_value AND m.web_perms = k.match_value)
    );

    SELECT COUNT(*) INTO v_matched_menus FROM tmp_aps_target_menus;
    IF v_matched_menus <> v_expected_menus THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Required APS or linkage menus/permissions are missing or disabled';
    END IF;

    -- 锁读当前角色在本次目标菜单范围内的全部 role_menu 行
    SELECT COUNT(*) INTO v_lock_cnt
    FROM role_menu rm
    JOIN tmp_aps_target_menus t ON t.menu_id = rm.menu_id
    WHERE rm.role_id = v_role_id
    FOR UPDATE;

    -- 2a. 清理重复有效 role_menu 行（每项仅保留最小主键）
    INSERT INTO tmp_aps_rm_keep (menu_id, keep_id)
    SELECT rm.menu_id, MIN(rm.id)
    FROM role_menu rm
    JOIN tmp_aps_target_menus t ON t.menu_id = rm.menu_id
    WHERE rm.role_id = v_role_id AND rm.deleted = 0
    GROUP BY rm.menu_id;

    INSERT INTO tmp_aps_rm_dups (id, menu_id, menu_key)
    SELECT rm.id, rm.menu_id, t.menu_key
    FROM role_menu rm
    JOIN tmp_aps_rm_keep k ON k.menu_id = rm.menu_id
    JOIN tmp_aps_target_menus t ON t.menu_id = rm.menu_id
    WHERE rm.role_id = v_role_id AND rm.deleted = 0 AND rm.id <> k.keep_id;

    INSERT INTO tmp_aps_grant_diff (grant_table, action, business_key, before_state, after_state)
    SELECT 'role_menu', 'DEDUPE', CONCAT(menu_key, '#id=', id), 'deleted=0(duplicate)', 'deleted=1'
    FROM tmp_aps_rm_dups
    ORDER BY id;

    UPDATE role_menu rm
    JOIN tmp_aps_rm_dups d ON d.id = rm.id
    SET rm.deleted = 1, rm.update_by = 1, rm.update_time = v_now
    WHERE rm.role_id = v_role_id AND rm.deleted = 0;

    -- 2b. 按业务键恢复已撤销的 role_menu 行（无有效行但存在历史撤销行时恢复最新主键）
    INSERT INTO tmp_aps_rm_restore (restore_id, menu_id, menu_key)
    SELECT MAX(rm.id), t.menu_id, t.menu_key
    FROM tmp_aps_target_menus t
    LEFT JOIN tmp_aps_rm_keep k ON k.menu_id = t.menu_id
    JOIN role_menu rm ON rm.role_id = v_role_id AND rm.menu_id = t.menu_id AND rm.deleted = 1
    WHERE k.menu_id IS NULL
    GROUP BY t.menu_id, t.menu_key;

    INSERT INTO tmp_aps_grant_diff (grant_table, action, business_key, before_state, after_state)
    SELECT 'role_menu', 'RESTORE', menu_key, 'deleted=1', 'deleted=0'
    FROM tmp_aps_rm_restore
    ORDER BY menu_id;

    UPDATE role_menu rm
    JOIN tmp_aps_rm_restore r ON r.restore_id = rm.id
    SET rm.deleted = 0, rm.update_by = 1, rm.update_time = v_now
    WHERE rm.role_id = v_role_id AND rm.deleted = 1;

    -- 2c. 补插完全缺失的 role_menu 行
    INSERT INTO tmp_aps_rm_insert (seq, menu_id, menu_key)
    SELECT ROW_NUMBER() OVER (ORDER BY t.menu_id), t.menu_id, t.menu_key
    FROM tmp_aps_target_menus t
    LEFT JOIN tmp_aps_rm_keep k ON k.menu_id = t.menu_id
    LEFT JOIN tmp_aps_rm_restore r ON r.menu_id = t.menu_id
    WHERE k.menu_id IS NULL AND r.menu_id IS NULL;

    INSERT INTO tmp_aps_grant_diff (grant_table, action, business_key, before_state, after_state)
    SELECT 'role_menu', 'INSERT', menu_key, 'absent', 'deleted=0'
    FROM tmp_aps_rm_insert
    ORDER BY seq;

    SELECT COALESCE(MAX(id), 0) INTO v_next_id FROM role_menu;
    INSERT INTO role_menu (id, role_id, menu_id, deleted, create_by, create_time, update_by, update_time)
    SELECT v_next_id + seq, v_role_id, menu_id, 0, 1, v_now, 1, v_now
    FROM tmp_aps_rm_insert
    ORDER BY seq;

    -- ============================================================
    -- 3. 合并 role_data_scope（101 款号分类、403 生产订单、801～803 排产三档均设为全部 view_type=10）
    -- ============================================================
    INSERT INTO tmp_aps_target_scopes (data_scope_type, scope_label) VALUES
        (101, 'PRODUCT_CATEGORY'),
        (403, 'PRODUCTION_ORDER'),
        (801, 'APS_NODE'),
        (802, 'APS_WORKFLOW'),
        (803, 'APS_PERIOD');

    SELECT COUNT(*) INTO v_lock_cnt
    FROM role_data_scope ds
    JOIN tmp_aps_target_scopes ts ON ts.data_scope_type = ds.data_scope_type
    WHERE ds.role_id = v_role_id
    FOR UPDATE;

    -- 3a. 为已有有效行选出唯一主保留行（优先保留已为 view_type=10 且 department_ids 为空的最小主键）
    INSERT INTO tmp_aps_ds_keep (data_scope_type, keep_id)
    SELECT ds.data_scope_type,
           COALESCE(
               MIN(CASE WHEN ds.view_type = 10 AND ds.department_ids IS NOT NULL AND JSON_LENGTH(ds.department_ids) = 0 THEN ds.id END),
               MIN(ds.id)
           )
    FROM role_data_scope ds
    JOIN tmp_aps_target_scopes ts ON ts.data_scope_type = ds.data_scope_type
    WHERE ds.role_id = v_role_id AND ds.deleted = 0
    GROUP BY ds.data_scope_type;

    -- 清理本次域内的重复有效行
    INSERT INTO tmp_aps_ds_dups (id, data_scope_type, view_type)
    SELECT ds.id, ds.data_scope_type, ds.view_type
    FROM role_data_scope ds
    JOIN tmp_aps_ds_keep k ON k.data_scope_type = ds.data_scope_type
    WHERE ds.role_id = v_role_id AND ds.deleted = 0 AND ds.id <> k.keep_id;

    INSERT INTO tmp_aps_grant_diff (grant_table, action, business_key, before_state, after_state)
    SELECT 'role_data_scope', 'DEDUPE', CONCAT('type=', data_scope_type, '#id=', id),
           CONCAT('deleted=0,view_type=', view_type), 'deleted=1'
    FROM tmp_aps_ds_dups
    ORDER BY id;

    UPDATE role_data_scope ds
    JOIN tmp_aps_ds_dups d ON d.id = ds.id
    SET ds.deleted = 1, ds.update_by = 1, ds.update_time = v_now
    WHERE ds.role_id = v_role_id AND ds.deleted = 0;

    -- 3b. 将较窄或部门数组未归一的主保留行升级为全部（view_type=10, department_ids='[]'）
    INSERT INTO tmp_aps_ds_upgrade (id, data_scope_type, old_view_type, old_dept_cnt)
    SELECT ds.id, ds.data_scope_type, ds.view_type, COALESCE(JSON_LENGTH(ds.department_ids), -1)
    FROM role_data_scope ds
    JOIN tmp_aps_ds_keep k ON k.keep_id = ds.id
    WHERE ds.role_id = v_role_id AND ds.deleted = 0
      AND (ds.view_type <> 10 OR ds.department_ids IS NULL OR JSON_LENGTH(ds.department_ids) <> 0);

    INSERT INTO tmp_aps_grant_diff (grant_table, action, business_key, before_state, after_state)
    SELECT 'role_data_scope', 'UPGRADE', CONCAT('type=', data_scope_type),
           CONCAT('view_type=', old_view_type, ',dept_cnt=', old_dept_cnt), 'view_type=10,dept_cnt=0'
    FROM tmp_aps_ds_upgrade
    ORDER BY data_scope_type;

    UPDATE role_data_scope ds
    JOIN tmp_aps_ds_upgrade u ON u.id = ds.id
    SET ds.view_type = 10, ds.department_ids = JSON_ARRAY(), ds.update_by = 1, ds.update_time = v_now
    WHERE ds.role_id = v_role_id AND ds.deleted = 0;

    -- 3c. 无有效行但存在历史撤销行时按业务类型恢复并设为全部
    INSERT INTO tmp_aps_ds_restore (restore_id, data_scope_type, old_view_type)
    SELECT r.restore_id, r.data_scope_type, ds.view_type
    FROM (
        SELECT ts.data_scope_type, MAX(x.id) AS restore_id
        FROM tmp_aps_target_scopes ts
        LEFT JOIN tmp_aps_ds_keep k ON k.data_scope_type = ts.data_scope_type
        JOIN role_data_scope x ON x.role_id = v_role_id AND x.data_scope_type = ts.data_scope_type AND x.deleted = 1
        WHERE k.data_scope_type IS NULL
        GROUP BY ts.data_scope_type
    ) r
    JOIN role_data_scope ds ON ds.id = r.restore_id;

    INSERT INTO tmp_aps_grant_diff (grant_table, action, business_key, before_state, after_state)
    SELECT 'role_data_scope', 'RESTORE', CONCAT('type=', data_scope_type),
           CONCAT('deleted=1,view_type=', old_view_type), 'deleted=0,view_type=10,dept_cnt=0'
    FROM tmp_aps_ds_restore
    ORDER BY data_scope_type;

    UPDATE role_data_scope ds
    JOIN tmp_aps_ds_restore r ON r.restore_id = ds.id
    SET ds.deleted = 0, ds.view_type = 10, ds.department_ids = JSON_ARRAY(), ds.update_by = 1, ds.update_time = v_now
    WHERE ds.role_id = v_role_id AND ds.deleted = 1;

    -- 3d. 补插完全缺失的数据范围类型
    INSERT INTO tmp_aps_ds_insert (seq, data_scope_type)
    SELECT ROW_NUMBER() OVER (ORDER BY ts.data_scope_type), ts.data_scope_type
    FROM tmp_aps_target_scopes ts
    LEFT JOIN tmp_aps_ds_keep k ON k.data_scope_type = ts.data_scope_type
    LEFT JOIN tmp_aps_ds_restore r ON r.data_scope_type = ts.data_scope_type
    WHERE k.data_scope_type IS NULL AND r.data_scope_type IS NULL;

    INSERT INTO tmp_aps_grant_diff (grant_table, action, business_key, before_state, after_state)
    SELECT 'role_data_scope', 'INSERT', CONCAT('type=', data_scope_type), 'absent', 'deleted=0,view_type=10,dept_cnt=0'
    FROM tmp_aps_ds_insert
    ORDER BY seq;

    SELECT COALESCE(MAX(id), 0) INTO v_next_id FROM role_data_scope;
    INSERT INTO role_data_scope (id, data_scope_type, view_type, department_ids, role_id, deleted, create_by, create_time, update_by, update_time)
    SELECT v_next_id + seq, data_scope_type, 10, JSON_ARRAY(), v_role_id, 0, 1, v_now, 1, v_now
    FROM tmp_aps_ds_insert
    ORDER BY seq;

    -- ============================================================
    -- 4. 合并 role_field_permission（action_type: 1=查看, 2=修改；只读与来源仅授 1）
    -- ============================================================

    -- 4.1 生产节点（apsNode）：40 项可写字段（1+2）+ 4 项只读审计（仅 1）
    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT 'apsNode', f.field_code, a.action_type
    FROM (VALUES
        ROW('name'), ROW('shortName'), ROW('externalId'), ROW('nodeType'), ROW('orderType'),
        ROW('sortOrder'), ROW('remark'),
        ROW('sourceType'), ROW('dateType'), ROW('dateSource'), ROW('termType'), ROW('materialSource'),
        ROW('mainMaterialFlag'), ROW('closeNeedQtyFlag'), ROW('processGroupType'), ROW('processGroupId'),
        ROW('sendType'), ROW('externalProcessId'), ROW('externalProcessIds'), ROW('processId'),
        ROW('processMatchType'), ROW('onlineFlag'), ROW('sendFactoryIds'), ROW('receiveFactoryIds'),
        ROW('belongFactoryIds'), ROW('materialCategoryIds'), ROW('reportNodeCode'),
        ROW('reachRate'), ROW('fullCapacityRate'), ROW('previousDayRate'), ROW('finishPercentType'),
        ROW('qtySource'), ROW('actualRateType'), ROW('handoverQtyType'), ROW('manualFinishFlag'),
        ROW('orderClosedFlag'), ROW('mergeFlag'), ROW('byFinishQtyFlag'), ROW('preciseTimeFlag'),
        ROW('releaseStockType')
    ) AS f(field_code)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type);

    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type) VALUES
        ('apsNode', 'createBy', 1), ('apsNode', 'createTime', 1),
        ('apsNode', 'updateBy', 1), ('apsNode', 'updateTime', 1);

    -- 4.2 生产流程主档与父组（apsWorkflow）：9 项主档 + 4 项父组可写（1+2）+ 4 项只读审计（仅 1）
    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT 'apsWorkflow', f.field_code, a.action_type
    FROM (VALUES
        ROW('name'), ROW('orderType'), ROW('reverseDateType'), ROW('startDateCalc'),
        ROW('orderClass'), ROW('billTag'), ROW('reportType'), ROW('forwardDateType'), ROW('delayDayType'),
        ROW('rows'), ROW('calculations'), ROW('terms'), ROW('children')
    ) AS f(field_code)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type);

    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type) VALUES
        ('apsWorkflow', 'createBy', 1), ('apsWorkflow', 'createTime', 1),
        ('apsWorkflow', 'updateBy', 1), ('apsWorkflow', 'updateTime', 1);

    -- 4.3 生产流程明细子资源（apsWorkflowRow、apsWorkflowChild、apsWorkflowCalc、apsWorkflowTerm）
    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT 'apsWorkflowRow', f.field_code, a.action_type
    FROM (VALUES
        ROW('nodeId'), ROW('scheduleType'), ROW('previousRowId'), ROW('nextRowId'),
        ROW('processGroupIds'), ROW('departmentIds'), ROW('sortOrder'), ROW('controlRowId'), ROW('endFlag')
    ) AS f(field_code)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type);

    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT 'apsWorkflowChild', f.field_code, a.action_type
    FROM (VALUES ROW('nodeId'), ROW('scheduleType'), ROW('sortOrder')) AS f(field_code)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type);

    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT 'apsWorkflowCalc', f.field_code, a.action_type
    FROM (VALUES ROW('startType'), ROW('startRowId'), ROW('targetRowId')) AS f(field_code)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type);

    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT 'apsWorkflowTerm', f.field_code, a.action_type
    FROM (VALUES ROW('workflowRowId'), ROW('mode')) AS f(field_code)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type);

    -- 4.4 生产周期主档与明细子资源（apsPeriod、apsPeriodRow、apsPeriodChild；汇总与相差天数仅授查看 1）
    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT 'apsPeriod', f.field_code, a.action_type
    FROM (VALUES
        ROW('name'), ROW('workflowId'), ROW('flexibleDays'), ROW('fabricWarningDays'),
        ROW('accessoryWarningDays'), ROW('categoryIds'), ROW('expiryLeadDays'), ROW('disabledFlag'),
        ROW('rows'), ROW('children')
    ) AS f(field_code)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type);

    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type) VALUES
        ('apsPeriod', 'createBy', 1), ('apsPeriod', 'createTime', 1),
        ('apsPeriod', 'updateBy', 1), ('apsPeriod', 'updateTime', 1);

    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT 'apsPeriodRow', f.field_code, a.action_type
    FROM (VALUES
        ROW('readyDays'), ROW('productionDays'), ROW('warningDays'), ROW('targetCapacity'), ROW('parallelFlag')
    ) AS f(field_code)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type);

    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type) VALUES
        ('apsPeriodRow', 'summaryDays', 1),
        ('apsPeriodRow', 'diffDays', 1);

    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT 'apsPeriodChild', f.field_code, a.action_type
    FROM (VALUES ROW('selectedFlag'), ROW('readyDays'), ROW('productionDays'), ROW('warningDays')) AS f(field_code)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type);

    -- 4.5 加工厂联动（nodeIds 授 1+2；反查与取数部门选择所需名称/编码/状态仅授查看 1）
    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type) VALUES
        ('partnerFactory', 'nodeIds', 1),
        ('partnerFactory', 'nodeIds', 2),
        ('partnerFactory', 'code', 1),
        ('partnerFactory', 'name', 1),
        ('partnerFactory', 'shortName', 1),
        ('partnerFactory', 'status', 1);

    -- 4.6 生产订单联动（含新增、编辑与周期节点重排所需全部单头及里程碑字段）
    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type) VALUES
        ('productionOrder', 'orderNo', 1),
        ('productionOrder', 'status', 1);

    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT r.resource_code, f.field_code, a.action_type
    FROM (VALUES ROW('productionOrder'), ROW('productionOrderCreate')) AS r(resource_code)
    CROSS JOIN (VALUES
        ROW('partyId'), ROW('orderDate'), ROW('deliveryDate'), ROW('plannedOfflineDate'),
        ROW('exFactoryDate'), ROW('cycleDays'), ROW('periodName'), ROW('milestones'),
        ROW('lines'), ROW('remark')
    ) AS f(field_code)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type);

    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT r.resource_code, f.field_code, a.action_type
    FROM (VALUES ROW('productionOrderMilestone'), ROW('productionOrderMilestoneCreate')) AS r(resource_code)
    CROSS JOIN (VALUES ROW('nodeName'), ROW('plannedDate'), ROW('actualDate'), ROW('remark')) AS f(field_code)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type);

    -- 4.7 上游来源档案字段查看权（仅授 1，不授修改权）
    INSERT INTO tmp_aps_target_fields (resource_code, field_code, action_type) VALUES
        ('processGroup', 'code', 1), ('processGroup', 'name', 1), ('processGroup', 'type', 1),
        ('processOperation', 'code', 1), ('processOperation', 'name', 1), ('processOperation', 'status', 1), ('processOperation', 'groupId', 1),
        ('processOutsource', 'code', 1), ('processOutsource', 'name', 1), ('processOutsource', 'outsourceType', 1), ('processOutsource', 'sendType', 1), ('processOutsource', 'status', 1),
        ('materialCategory', 'code', 1), ('materialCategory', 'name', 1), ('materialCategory', 'kindId', 1), ('materialCategory', 'disabledFlag', 1),
        ('productCategory', 'code', 1), ('productCategory', 'name', 1), ('productCategory', 'parentId', 1);

    -- 4.8 已发布动态字段（从 support_page_design 提取本次相关资源中 active=true 的字段，补查看/修改及 _new 新增填写权）
    INSERT IGNORE INTO tmp_aps_target_fields (resource_code, field_code, action_type)
    SELECT d.resource_code,
           IF(s.suffix = '', jt.field_code, CONCAT(jt.field_code, s.suffix)),
           a.action_type
    FROM support_page_design d
    JOIN JSON_TABLE(
        d.layout_text,
        '$.fields[*]' COLUMNS (
            field_code VARCHAR(48) PATH '$.code',
            active VARCHAR(16) PATH '$.active'
        )
    ) AS jt ON LOWER(jt.active) IN ('true', '1') AND jt.field_code IS NOT NULL AND jt.field_code <> ''
    CROSS JOIN (VALUES ROW(''), ROW('_new')) AS s(suffix)
    CROSS JOIN (VALUES ROW(1), ROW(2)) AS a(action_type)
    WHERE d.resource_code IN ('apsNode', 'apsWorkflow', 'apsPeriod', 'partnerFactory', 'productionOrder');

    -- 锁读当前角色在本次目标字段范围内的全部历史与有效授权行
    SELECT COUNT(*) INTO v_lock_cnt
    FROM role_field_permission fp
    JOIN tmp_aps_target_fields tf
      ON tf.resource_code = fp.resource_code
     AND tf.field_code = fp.field_code
     AND tf.action_type = fp.action_type
    WHERE fp.role_id = v_role_id
    FOR UPDATE;

    -- 4a. 按唯一业务键恢复已撤销的字段授权行
    INSERT INTO tmp_aps_fp_restore (id, resource_code, field_code, action_type)
    SELECT fp.id, fp.resource_code, fp.field_code, fp.action_type
    FROM role_field_permission fp
    JOIN tmp_aps_target_fields tf
      ON tf.resource_code = fp.resource_code
     AND tf.field_code = fp.field_code
     AND tf.action_type = fp.action_type
    WHERE fp.role_id = v_role_id AND fp.deleted = 1;

    INSERT INTO tmp_aps_grant_diff (grant_table, action, business_key, before_state, after_state)
    SELECT 'role_field_permission', 'RESTORE',
           CONCAT(resource_code, '.', field_code, ':', action_type), 'deleted=1', 'deleted=0'
    FROM tmp_aps_fp_restore
    ORDER BY resource_code, field_code, action_type;

    UPDATE role_field_permission fp
    JOIN tmp_aps_fp_restore r ON r.id = fp.id
    SET fp.deleted = 0, fp.update_by = 1, fp.update_time = v_now
    WHERE fp.role_id = v_role_id AND fp.deleted = 1;

    -- 4b. 补插完全缺失的字段授权行（已为 deleted=0 的项自动跳过不改更新时间）
    INSERT INTO tmp_aps_fp_insert (seq, resource_code, field_code, action_type)
    SELECT ROW_NUMBER() OVER (ORDER BY tf.resource_code, tf.field_code, tf.action_type),
           tf.resource_code, tf.field_code, tf.action_type
    FROM tmp_aps_target_fields tf
    LEFT JOIN role_field_permission fp
      ON fp.role_id = v_role_id
     AND fp.resource_code = tf.resource_code
     AND fp.field_code = tf.field_code
     AND fp.action_type = tf.action_type
    WHERE fp.id IS NULL;

    INSERT INTO tmp_aps_grant_diff (grant_table, action, business_key, before_state, after_state)
    SELECT 'role_field_permission', 'INSERT',
           CONCAT(resource_code, '.', field_code, ':', action_type), 'absent', 'deleted=0'
    FROM tmp_aps_fp_insert
    ORDER BY seq;

    SELECT COALESCE(MAX(id), 0) INTO v_next_id FROM role_field_permission;
    INSERT INTO role_field_permission (id, role_id, resource_code, field_code, action_type, deleted, create_by, create_time, update_by, update_time)
    SELECT v_next_id + seq, v_role_id, resource_code, field_code, action_type, 0, 1, v_now, 1, v_now
    FROM tmp_aps_fp_insert
    ORDER BY seq;

    -- ============================================================
    -- 5. 锁内收齐全部有效受影响账号（无实际差异时为空，避免误注销会话）
    -- ============================================================
    SELECT COUNT(*) INTO v_diff_count FROM tmp_aps_grant_diff;
    IF v_diff_count > 0 THEN
        INSERT INTO tmp_aps_affected_users (user_id, username, real_name, disabled_flag, administrator_flag)
        SELECT DISTINCT u.id, u.username, u.real_name, u.disabled_flag, u.administrator_flag
        FROM user_role ur
        JOIN `user` u ON u.id = ur.user_id AND u.deleted = 0
        WHERE ur.role_id = v_role_id AND ur.deleted = 0
        ORDER BY u.administrator_flag ASC, u.id ASC;
    END IF;

    COMMIT;

    -- 单次扫描临时表汇总指标，避免 MySQL 单条语句重复打开同一临时表（ERROR 1137）
    SELECT
        COALESCE(SUM(grant_table = 'role_menu'), 0),
        COALESCE(SUM(grant_table = 'role_data_scope'), 0),
        COALESCE(SUM(grant_table = 'role_field_permission'), 0)
    INTO v_menu_changes, v_scope_changes, v_field_changes
    FROM tmp_aps_grant_diff;

    SELECT COUNT(*) INTO v_affected_cnt FROM tmp_aps_affected_users;

    -- 结果集 1：执行汇总（revocation_required='YES' 时按结果集 3 逐人调用 DELETE /admin/user/sessions）
    SELECT
        v_role_id AS role_id,
        'ADMIN' AS role_code,
        v_diff_count AS total_changes,
        v_menu_changes AS menu_changes,
        v_scope_changes AS scope_changes,
        v_field_changes AS field_changes,
        v_affected_cnt AS affected_user_count,
        IF(v_diff_count > 0, 'YES', 'NO') AS revocation_required;

    -- 结果集 2：锁内实际授权变更差异明细
    SELECT grant_table, action, business_key, before_state, after_state
    FROM tmp_aps_grant_diff
    ORDER BY diff_id;

    -- 结果集 3：去重受影响账号核销清单（提交后逐账号注销，当前操作人自身最后处理；无差异为空）
    SELECT user_id, username, real_name, disabled_flag, administrator_flag
    FROM tmp_aps_affected_users
    ORDER BY administrator_flag ASC, user_id ASC;

    DROP TEMPORARY TABLE IF EXISTS
        tmp_aps_menu_keys, tmp_aps_target_menus, tmp_aps_rm_keep, tmp_aps_rm_dups,
        tmp_aps_rm_restore, tmp_aps_rm_insert,
        tmp_aps_target_scopes, tmp_aps_ds_keep, tmp_aps_ds_dups, tmp_aps_ds_upgrade,
        tmp_aps_ds_restore, tmp_aps_ds_insert,
        tmp_aps_target_fields, tmp_aps_fp_restore, tmp_aps_fp_insert,
        tmp_aps_grant_diff, tmp_aps_affected_users;
END$$
DELIMITER ;

CALL di_plus_aps_admin_grant_20261228_20();
DROP PROCEDURE di_plus_aps_admin_grant_20261228_20;
