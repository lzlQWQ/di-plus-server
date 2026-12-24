-- 工序档案领域 · 目录、页面与操作权限（兼容复用已有 ARCHIVE_ROOT 或新建，新增二级目录 ARCHIVE_PROCESS_ROOT、4 页面、44 项操作权限，不预授 role_menu）
-- 作者：lzl
-- 升级前先核对：① ARCHIVE_ROOT 目录不存在（自动新建）或仅存在 1 条有效目录（直接复用），无多条或异常残留；
-- ② ARCHIVE_PROCESS_ROOT、4 个页面 menu_no 及全部 44 条新增操作权限（api_perms / web_perms）全局无重复；
-- 任一核验失败立即中断升级。执行期间暂停菜单写入，所有按钮 parent_id 与 context_menu_id 均指向所属页面。

DROP PROCEDURE IF EXISTS `di_plus_check_process_menus_20261223_23`;
DELIMITER $$
CREATE PROCEDURE `di_plus_check_process_menus_20261223_23`()
BEGIN
    IF (SELECT COUNT(*) FROM `menu` WHERE `menu_no` = 'ARCHIVE_ROOT' AND `menu_type` = 1 AND `deleted` = 0) > 1
        OR EXISTS (
            SELECT 1 FROM `menu`
            WHERE `menu_no` = 'ARCHIVE_ROOT'
              AND (`menu_type` <> 1 OR `deleted` <> 0)
        ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid or duplicate ARCHIVE_ROOT directory detected';
    END IF;
    IF EXISTS (
        SELECT 1 FROM `menu`
        WHERE `menu_no` IN (
            'ARCHIVE_PROCESS_ROOT',
            'PROCESS_GROUP', 'PROCESS_OPERATION', 'PROCESS_OUTSOURCE', 'PROCESS_PART'
        )
           OR `api_perms` IN (
            'process:group:query', 'process:group:create', 'process:group:update',
            'process:group:delete', 'process:group:sort', 'process:group:export', 'process:group:logQuery',
            'process:category:query', 'process:category:create', 'process:category:update',
            'process:category:delete', 'process:category:sort', 'process:category:move',
            'process:operation:query', 'process:operation:create', 'process:operation:update',
            'process:operation:delete', 'process:operation:enable', 'process:operation:disable',
            'process:operation:audit', 'process:operation:unaudit', 'process:operation:sort',
            'process:operation:move', 'process:operation:generatePre', 'process:operation:import',
            'process:operation:export', 'process:operation:logQuery',
            'process:outsource:query', 'process:outsource:create', 'process:outsource:update',
            'process:outsource:delete', 'process:outsource:export', 'process:outsource:logQuery',
            'process:part:query', 'process:part:create', 'process:part:update',
            'process:part:delete', 'process:part:enable', 'process:part:disable',
            'process:part:sort', 'process:part:move', 'process:part:import',
            'process:part:export', 'process:part:logQuery'
        )
           OR `web_perms` IN (
            'process:group:query', 'process:group:create', 'process:group:update',
            'process:group:delete', 'process:group:sort', 'process:group:export', 'process:group:logQuery',
            'process:category:query', 'process:category:create', 'process:category:update',
            'process:category:delete', 'process:category:sort', 'process:category:move',
            'process:operation:query', 'process:operation:create', 'process:operation:update',
            'process:operation:delete', 'process:operation:enable', 'process:operation:disable',
            'process:operation:audit', 'process:operation:unaudit', 'process:operation:sort',
            'process:operation:move', 'process:operation:generatePre', 'process:operation:import',
            'process:operation:export', 'process:operation:logQuery',
            'process:outsource:query', 'process:outsource:create', 'process:outsource:update',
            'process:outsource:delete', 'process:outsource:export', 'process:outsource:logQuery',
            'process:part:query', 'process:part:create', 'process:part:update',
            'process:part:delete', 'process:part:enable', 'process:part:disable',
            'process:part:sort', 'process:part:move', 'process:part:import',
            'process:part:export', 'process:part:logQuery'
        )
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Duplicate ARCHIVE_PROCESS_ROOT/PROCESS_* menu or process:* permissions detected';
    END IF;
END$$
DELIMITER ;
CALL `di_plus_check_process_menus_20261223_23`();
DROP PROCEDURE `di_plus_check_process_menus_20261223_23`;

SET @menu_id = (SELECT COALESCE(MAX(`id`), 0) FROM `menu`);
SET @archive_root = (SELECT `id` FROM `menu` WHERE `menu_no` = 'ARCHIVE_ROOT' AND `menu_type` = 1 AND `deleted` = 0);

-- 一级目录：档案（目标库已存在唯一有效 ARCHIVE_ROOT 目录时直接复用，不存在时新建）
SET @new_archive_root_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
SELECT @new_archive_root_id, 'ARCHIVE_ROOT', '档案', 1, 0, 50, '/business/archive', NULL, 1, NULL, NULL, 'FolderOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP
FROM DUAL
WHERE @archive_root IS NULL;
SET @menu_id = IF(@archive_root IS NULL, @new_archive_root_id, @menu_id);
SET @archive_root = COALESCE(@archive_root, @new_archive_root_id);

-- 二级目录：工序档案（挂载于 ARCHIVE_ROOT 下）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'ARCHIVE_PROCESS_ROOT', '工序档案', 1, @archive_root, 20, '/business/archive/process', NULL, 1, NULL, NULL, 'DeploymentUnitOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @process_root = @menu_id;

-- 页面 1：工序组档案（7 项操作）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PROCESS_GROUP', '工序组档案', 2, @process_root, 1, '/business/process/group/list', '/business/process/group/list.vue', 1, NULL, NULL, 'GroupOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @process_group_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @process_group_page, 1, NULL, NULL, 1, 'process:group:query', 'process:group:query', NULL, @process_group_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @process_group_page, 2, NULL, NULL, 1, 'process:group:create', 'process:group:create', NULL, @process_group_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @process_group_page, 3, NULL, NULL, 1, 'process:group:update', 'process:group:update', NULL, @process_group_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @process_group_page, 4, NULL, NULL, 1, 'process:group:delete', 'process:group:delete', NULL, @process_group_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '排序', 3, @process_group_page, 5, NULL, NULL, 1, 'process:group:sort', 'process:group:sort', NULL, @process_group_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导出', 3, @process_group_page, 6, NULL, NULL, 1, 'process:group:export', 'process:group:export', NULL, @process_group_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '变更记录', 3, @process_group_page, 7, NULL, NULL, 1, 'process:group:logQuery', 'process:group:logQuery', NULL, @process_group_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

-- 页面 2：工序档案（工序分类 6 项 + 工序主档 14 项 = 20 项操作）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PROCESS_OPERATION', '工序档案', 2, @process_root, 2, '/business/process/operation/list', '/business/process/operation/list.vue', 1, NULL, NULL, 'BranchesOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @process_operation_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '工序分类查询', 3, @process_operation_page, 1, NULL, NULL, 1, 'process:category:query', 'process:category:query', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '工序分类新建', 3, @process_operation_page, 2, NULL, NULL, 1, 'process:category:create', 'process:category:create', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '工序分类编辑', 3, @process_operation_page, 3, NULL, NULL, 1, 'process:category:update', 'process:category:update', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '工序分类删除', 3, @process_operation_page, 4, NULL, NULL, 1, 'process:category:delete', 'process:category:delete', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '工序分类排序', 3, @process_operation_page, 5, NULL, NULL, 1, 'process:category:sort', 'process:category:sort', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '工序分类移动', 3, @process_operation_page, 6, NULL, NULL, 1, 'process:category:move', 'process:category:move', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @process_operation_page, 7, NULL, NULL, 1, 'process:operation:query', 'process:operation:query', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @process_operation_page, 8, NULL, NULL, 1, 'process:operation:create', 'process:operation:create', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @process_operation_page, 9, NULL, NULL, 1, 'process:operation:update', 'process:operation:update', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @process_operation_page, 10, NULL, NULL, 1, 'process:operation:delete', 'process:operation:delete', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启用', 3, @process_operation_page, 11, NULL, NULL, 1, 'process:operation:enable', 'process:operation:enable', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '停用', 3, @process_operation_page, 12, NULL, NULL, 1, 'process:operation:disable', 'process:operation:disable', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '审核', 3, @process_operation_page, 13, NULL, NULL, 1, 'process:operation:audit', 'process:operation:audit', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '撤销审核', 3, @process_operation_page, 14, NULL, NULL, 1, 'process:operation:unaudit', 'process:operation:unaudit', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '排序', 3, @process_operation_page, 15, NULL, NULL, 1, 'process:operation:sort', 'process:operation:sort', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '移动分类', 3, @process_operation_page, 16, NULL, NULL, 1, 'process:operation:move', 'process:operation:move', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '前置工序生成', 3, @process_operation_page, 17, NULL, NULL, 1, 'process:operation:generatePre', 'process:operation:generatePre', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @process_operation_page, 18, NULL, NULL, 1, 'process:operation:import', 'process:operation:import', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导出', 3, @process_operation_page, 19, NULL, NULL, 1, 'process:operation:export', 'process:operation:export', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '变更记录', 3, @process_operation_page, 20, NULL, NULL, 1, 'process:operation:logQuery', 'process:operation:logQuery', NULL, @process_operation_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

-- 页面 3：外发工序（6 项操作）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PROCESS_OUTSOURCE', '外发工序', 2, @process_root, 3, '/business/process/outsource/list', '/business/process/outsource/list.vue', 1, NULL, NULL, 'ShareAltOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @process_outsource_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @process_outsource_page, 1, NULL, NULL, 1, 'process:outsource:query', 'process:outsource:query', NULL, @process_outsource_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @process_outsource_page, 2, NULL, NULL, 1, 'process:outsource:create', 'process:outsource:create', NULL, @process_outsource_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @process_outsource_page, 3, NULL, NULL, 1, 'process:outsource:update', 'process:outsource:update', NULL, @process_outsource_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @process_outsource_page, 4, NULL, NULL, 1, 'process:outsource:delete', 'process:outsource:delete', NULL, @process_outsource_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导出', 3, @process_outsource_page, 5, NULL, NULL, 1, 'process:outsource:export', 'process:outsource:export', NULL, @process_outsource_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '变更记录', 3, @process_outsource_page, 6, NULL, NULL, 1, 'process:outsource:logQuery', 'process:outsource:logQuery', NULL, @process_outsource_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

-- 页面 4：部位档案（11 项操作）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PROCESS_PART', '部位档案', 2, @process_root, 4, '/business/process/part/list', '/business/process/part/list.vue', 1, NULL, NULL, 'AppstoreOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @process_part_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @process_part_page, 1, NULL, NULL, 1, 'process:part:query', 'process:part:query', NULL, @process_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @process_part_page, 2, NULL, NULL, 1, 'process:part:create', 'process:part:create', NULL, @process_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @process_part_page, 3, NULL, NULL, 1, 'process:part:update', 'process:part:update', NULL, @process_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @process_part_page, 4, NULL, NULL, 1, 'process:part:delete', 'process:part:delete', NULL, @process_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启用', 3, @process_part_page, 5, NULL, NULL, 1, 'process:part:enable', 'process:part:enable', NULL, @process_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '停用', 3, @process_part_page, 6, NULL, NULL, 1, 'process:part:disable', 'process:part:disable', NULL, @process_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '排序', 3, @process_part_page, 7, NULL, NULL, 1, 'process:part:sort', 'process:part:sort', NULL, @process_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '移动', 3, @process_part_page, 8, NULL, NULL, 1, 'process:part:move', 'process:part:move', NULL, @process_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @process_part_page, 9, NULL, NULL, 1, 'process:part:import', 'process:part:import', NULL, @process_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导出', 3, @process_part_page, 10, NULL, NULL, 1, 'process:part:export', 'process:part:export', NULL, @process_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '变更记录', 3, @process_part_page, 11, NULL, NULL, 1, 'process:part:logQuery', 'process:part:logQuery', NULL, @process_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
