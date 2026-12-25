-- 产品基础档案、款工艺路线与物料超数控制 · 目录、页面与操作权限（优先复用 V20261224.23 归并后的 ARCHIVE_ROOT / PRODUCT_ROOT / BASIC_ROOT，仅在缺失时新建兜底目录；新增 5 个页面、51 项操作权限，不预授 role_menu）
-- 作者：lzl
-- 升级前先核对：① ARCHIVE_ROOT、PRODUCT_ROOT、BASIC_ROOT 各自为 0 条或 1 条有效启用目录，无多条或异常残留；
-- ② 5 个页面 menu_no/path/component、兜底目录（仅当缺失对应目录时新建）及全部 51 条新增操作权限（api_perms / web_perms）全局无重复；
-- 任一核验失败立即中断升级。执行期间暂停菜单写入，所有按钮 parent_id 与 context_menu_id 均指向所属页面。

DROP PROCEDURE IF EXISTS `di_plus_check_archive_tech_route_control_menus_20261224_27`;
DELIMITER $$
CREATE PROCEDURE `di_plus_check_archive_tech_route_control_menus_20261224_27`()
BEGIN
    IF (SELECT COUNT(*) FROM `menu` WHERE `menu_no` = 'ARCHIVE_ROOT' AND `menu_type` = 1 AND `deleted` = 0 AND `disabled_flag` = 0) > 1
        OR EXISTS (
            SELECT 1 FROM `menu`
            WHERE `menu_no` = 'ARCHIVE_ROOT'
              AND (`menu_type` <> 1 OR `deleted` <> 0 OR `disabled_flag` <> 0)
        ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid or duplicate ARCHIVE_ROOT directory detected';
    END IF;
    IF (SELECT COUNT(*) FROM `menu` WHERE `menu_no` = 'PRODUCT_ROOT' AND `menu_type` = 1 AND `deleted` = 0 AND `disabled_flag` = 0) > 1
        OR EXISTS (
            SELECT 1 FROM `menu`
            WHERE `menu_no` = 'PRODUCT_ROOT'
              AND (`menu_type` <> 1 OR `deleted` <> 0 OR `disabled_flag` <> 0)
        ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid or duplicate PRODUCT_ROOT directory detected';
    END IF;
    IF (SELECT COUNT(*) FROM `menu` WHERE `menu_no` = 'BASIC_ROOT' AND `menu_type` = 1 AND `deleted` = 0 AND `disabled_flag` = 0) > 1
        OR EXISTS (
            SELECT 1 FROM `menu`
            WHERE `menu_no` = 'BASIC_ROOT'
              AND (`menu_type` <> 1 OR `deleted` <> 0 OR `disabled_flag` <> 0)
        ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invalid or duplicate BASIC_ROOT directory detected';
    END IF;
    IF EXISTS (
        SELECT 1 FROM `menu`
        WHERE `menu_no` IN (
            'ARCHIVE_PRODUCT_ROOT', 'ARCHIVE_BASIC_ROOT',
            'PRODUCT_SUIT_PART', 'PRODUCT_SIZE_PART', 'PRODUCT_CRAFT',
            'PRODUCT_ITEM_ROUTE', 'MATERIAL_OVERAGE_CONTROL'
        )
           OR `path` IN (
            '/business/archive/product', '/business/archive/basic',
            '/business/product/suit-part/list', '/business/product/size-part/list', '/business/product/craft/list',
            '/business/product/item-route/list', '/business/material/overage-control/list'
        )
           OR `component` IN (
            '/business/product/suit-part/list.vue', '/business/product/size-part/list.vue', '/business/product/craft/list.vue',
            '/business/product/item-route/list.vue', '/business/material/overage-control/list.vue'
        )
           OR `api_perms` IN (
            'product:suitPart:query', 'product:suitPart:create', 'product:suitPart:update',
            'product:suitPart:delete', 'product:suitPart:export', 'product:suitPart:logQuery',
            'product:sizePartCategory:query', 'product:sizePartCategory:create', 'product:sizePartCategory:update',
            'product:sizePartCategory:delete', 'product:sizePartCategory:sort', 'product:sizePartCategory:move',
            'product:sizePart:query', 'product:sizePart:create', 'product:sizePart:update',
            'product:sizePart:delete', 'product:sizePart:enable', 'product:sizePart:disable',
            'product:sizePart:sort', 'product:sizePart:move', 'product:sizePart:import',
            'product:sizePart:export', 'product:sizePart:logQuery',
            'product:craftCategory:query', 'product:craftCategory:create', 'product:craftCategory:update',
            'product:craftCategory:delete', 'product:craftCategory:sort', 'product:craftCategory:move',
            'product:craft:query', 'product:craft:create', 'product:craft:update',
            'product:craft:delete', 'product:craft:export', 'product:craft:logQuery',
            'product:route:query', 'product:route:save', 'product:route:delete',
            'product:route:copy', 'product:route:audit', 'product:route:unaudit', 'product:route:logQuery',
            'material:control:query', 'material:control:create', 'material:control:update',
            'material:control:delete', 'material:control:audit', 'material:control:unaudit',
            'material:control:import', 'material:control:export', 'material:control:logQuery'
        )
           OR `web_perms` IN (
            'product:suitPart:query', 'product:suitPart:create', 'product:suitPart:update',
            'product:suitPart:delete', 'product:suitPart:export', 'product:suitPart:logQuery',
            'product:sizePartCategory:query', 'product:sizePartCategory:create', 'product:sizePartCategory:update',
            'product:sizePartCategory:delete', 'product:sizePartCategory:sort', 'product:sizePartCategory:move',
            'product:sizePart:query', 'product:sizePart:create', 'product:sizePart:update',
            'product:sizePart:delete', 'product:sizePart:enable', 'product:sizePart:disable',
            'product:sizePart:sort', 'product:sizePart:move', 'product:sizePart:import',
            'product:sizePart:export', 'product:sizePart:logQuery',
            'product:craftCategory:query', 'product:craftCategory:create', 'product:craftCategory:update',
            'product:craftCategory:delete', 'product:craftCategory:sort', 'product:craftCategory:move',
            'product:craft:query', 'product:craft:create', 'product:craft:update',
            'product:craft:delete', 'product:craft:export', 'product:craft:logQuery',
            'product:route:query', 'product:route:save', 'product:route:delete',
            'product:route:copy', 'product:route:audit', 'product:route:unaudit', 'product:route:logQuery',
            'material:control:query', 'material:control:create', 'material:control:update',
            'material:control:delete', 'material:control:audit', 'material:control:unaudit',
            'material:control:import', 'material:control:export', 'material:control:logQuery'
        )
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Duplicate archive tech/route/control menu or permissions detected';
    END IF;
END$$
DELIMITER ;
CALL `di_plus_check_archive_tech_route_control_menus_20261224_27`();
DROP PROCEDURE `di_plus_check_archive_tech_route_control_menus_20261224_27`;

SET @menu_id = (SELECT COALESCE(MAX(`id`), 0) FROM `menu`);
SET @archive_root = (SELECT `id` FROM `menu` WHERE `menu_no` = 'ARCHIVE_ROOT' AND `menu_type` = 1 AND `deleted` = 0 AND `disabled_flag` = 0);

-- 一级目录：档案（目标库已存在唯一有效 ARCHIVE_ROOT 目录时直接复用，不存在时新建）
SET @new_archive_root_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
SELECT @new_archive_root_id, 'ARCHIVE_ROOT', '档案管理', 1, 0, 10, '/business/archive', NULL, 1, NULL, NULL, 'FolderOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP
FROM DUAL
WHERE @archive_root IS NULL;
SET @menu_id = IF(@archive_root IS NULL, @new_archive_root_id, @menu_id);
SET @archive_root = COALESCE(@archive_root, @new_archive_root_id);

-- 二级目录 1：产品档案（优先复用已归并至 ARCHIVE_ROOT 下的 PRODUCT_ROOT，不存在时新建 ARCHIVE_PRODUCT_ROOT）
SET @archive_product_root = (SELECT `id` FROM `menu` WHERE `menu_no` = 'PRODUCT_ROOT' AND `menu_type` = 1 AND `deleted` = 0 AND `disabled_flag` = 0);
SET @new_product_root_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
SELECT @new_product_root_id, 'ARCHIVE_PRODUCT_ROOT', '产品档案', 1, @archive_root, 50, '/business/archive/product', NULL, 1, NULL, NULL, 'AppstoreOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP
FROM DUAL
WHERE @archive_product_root IS NULL;
SET @menu_id = IF(@archive_product_root IS NULL, @new_product_root_id, @menu_id);
SET @archive_product_root = COALESCE(@archive_product_root, @new_product_root_id);

-- 页面 1：套装部位档案（6 项操作）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PRODUCT_SUIT_PART', '套装部位档案', 2, @archive_product_root, 60, '/business/product/suit-part/list', '/business/product/suit-part/list.vue', 1, NULL, NULL, 'BlockOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @product_suit_part_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @product_suit_part_page, 1, NULL, NULL, 1, 'product:suitPart:query', 'product:suitPart:query', NULL, @product_suit_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @product_suit_part_page, 2, NULL, NULL, 1, 'product:suitPart:create', 'product:suitPart:create', NULL, @product_suit_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @product_suit_part_page, 3, NULL, NULL, 1, 'product:suitPart:update', 'product:suitPart:update', NULL, @product_suit_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @product_suit_part_page, 4, NULL, NULL, 1, 'product:suitPart:delete', 'product:suitPart:delete', NULL, @product_suit_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导出', 3, @product_suit_part_page, 5, NULL, NULL, 1, 'product:suitPart:export', 'product:suitPart:export', NULL, @product_suit_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '变更记录', 3, @product_suit_part_page, 6, NULL, NULL, 1, 'product:suitPart:logQuery', 'product:suitPart:logQuery', NULL, @product_suit_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

-- 页面 2：尺寸部位档案（分类 6 项 + 部位 11 项 = 17 项操作）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PRODUCT_SIZE_PART', '尺寸部位档案', 2, @archive_product_root, 70, '/business/product/size-part/list', '/business/product/size-part/list.vue', 1, NULL, NULL, 'ColumnWidthOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @product_size_part_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类查询', 3, @product_size_part_page, 1, NULL, NULL, 1, 'product:sizePartCategory:query', 'product:sizePartCategory:query', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类新建', 3, @product_size_part_page, 2, NULL, NULL, 1, 'product:sizePartCategory:create', 'product:sizePartCategory:create', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类编辑', 3, @product_size_part_page, 3, NULL, NULL, 1, 'product:sizePartCategory:update', 'product:sizePartCategory:update', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类删除', 3, @product_size_part_page, 4, NULL, NULL, 1, 'product:sizePartCategory:delete', 'product:sizePartCategory:delete', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类排序', 3, @product_size_part_page, 5, NULL, NULL, 1, 'product:sizePartCategory:sort', 'product:sizePartCategory:sort', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类移动', 3, @product_size_part_page, 6, NULL, NULL, 1, 'product:sizePartCategory:move', 'product:sizePartCategory:move', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @product_size_part_page, 7, NULL, NULL, 1, 'product:sizePart:query', 'product:sizePart:query', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @product_size_part_page, 8, NULL, NULL, 1, 'product:sizePart:create', 'product:sizePart:create', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @product_size_part_page, 9, NULL, NULL, 1, 'product:sizePart:update', 'product:sizePart:update', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @product_size_part_page, 10, NULL, NULL, 1, 'product:sizePart:delete', 'product:sizePart:delete', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启用', 3, @product_size_part_page, 11, NULL, NULL, 1, 'product:sizePart:enable', 'product:sizePart:enable', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '停用', 3, @product_size_part_page, 12, NULL, NULL, 1, 'product:sizePart:disable', 'product:sizePart:disable', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '排序', 3, @product_size_part_page, 13, NULL, NULL, 1, 'product:sizePart:sort', 'product:sizePart:sort', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '移动分类', 3, @product_size_part_page, 14, NULL, NULL, 1, 'product:sizePart:move', 'product:sizePart:move', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @product_size_part_page, 15, NULL, NULL, 1, 'product:sizePart:import', 'product:sizePart:import', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导出', 3, @product_size_part_page, 16, NULL, NULL, 1, 'product:sizePart:export', 'product:sizePart:export', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '变更记录', 3, @product_size_part_page, 17, NULL, NULL, 1, 'product:sizePart:logQuery', 'product:sizePart:logQuery', NULL, @product_size_part_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

-- 页面 3：工艺说明（分类 6 项 + 明细 6 项 = 12 项操作）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PRODUCT_CRAFT', '工艺说明', 2, @archive_product_root, 80, '/business/product/craft/list', '/business/product/craft/list.vue', 1, NULL, NULL, 'FileTextOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @product_craft_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类查询', 3, @product_craft_page, 1, NULL, NULL, 1, 'product:craftCategory:query', 'product:craftCategory:query', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类新建', 3, @product_craft_page, 2, NULL, NULL, 1, 'product:craftCategory:create', 'product:craftCategory:create', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类编辑', 3, @product_craft_page, 3, NULL, NULL, 1, 'product:craftCategory:update', 'product:craftCategory:update', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类删除', 3, @product_craft_page, 4, NULL, NULL, 1, 'product:craftCategory:delete', 'product:craftCategory:delete', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类排序', 3, @product_craft_page, 5, NULL, NULL, 1, 'product:craftCategory:sort', 'product:craftCategory:sort', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '分类移动', 3, @product_craft_page, 6, NULL, NULL, 1, 'product:craftCategory:move', 'product:craftCategory:move', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @product_craft_page, 7, NULL, NULL, 1, 'product:craft:query', 'product:craft:query', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @product_craft_page, 8, NULL, NULL, 1, 'product:craft:create', 'product:craft:create', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @product_craft_page, 9, NULL, NULL, 1, 'product:craft:update', 'product:craft:update', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @product_craft_page, 10, NULL, NULL, 1, 'product:craft:delete', 'product:craft:delete', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导出', 3, @product_craft_page, 11, NULL, NULL, 1, 'product:craft:export', 'product:craft:export', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '变更记录', 3, @product_craft_page, 12, NULL, NULL, 1, 'product:craft:logQuery', 'product:craft:logQuery', NULL, @product_craft_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

-- 二级目录 2：基础档案（优先复用已归并至 ARCHIVE_ROOT 下的 BASIC_ROOT，不存在时新建 ARCHIVE_BASIC_ROOT）
SET @archive_basic_root = (SELECT `id` FROM `menu` WHERE `menu_no` = 'BASIC_ROOT' AND `menu_type` = 1 AND `deleted` = 0 AND `disabled_flag` = 0);
SET @new_basic_root_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
SELECT @new_basic_root_id, 'ARCHIVE_BASIC_ROOT', '基础档案', 1, @archive_root, 40, '/business/archive/basic', NULL, 1, NULL, NULL, 'ProfileOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP
FROM DUAL
WHERE @archive_basic_root IS NULL;
SET @menu_id = IF(@archive_basic_root IS NULL, @new_basic_root_id, @menu_id);
SET @archive_basic_root = COALESCE(@archive_basic_root, @new_basic_root_id);

-- 页面 4：款工艺路线（7 项操作）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'PRODUCT_ITEM_ROUTE', '款工艺路线', 2, @archive_basic_root, 140, '/business/product/item-route/list', '/business/product/item-route/list.vue', 1, NULL, NULL, 'NodeIndexOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @product_item_route_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @product_item_route_page, 1, NULL, NULL, 1, 'product:route:query', 'product:route:query', NULL, @product_item_route_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '保存', 3, @product_item_route_page, 2, NULL, NULL, 1, 'product:route:save', 'product:route:save', NULL, @product_item_route_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @product_item_route_page, 3, NULL, NULL, 1, 'product:route:delete', 'product:route:delete', NULL, @product_item_route_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '复制工艺', 3, @product_item_route_page, 4, NULL, NULL, 1, 'product:route:copy', 'product:route:copy', NULL, @product_item_route_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '审核', 3, @product_item_route_page, 5, NULL, NULL, 1, 'product:route:audit', 'product:route:audit', NULL, @product_item_route_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '撤消审核', 3, @product_item_route_page, 6, NULL, NULL, 1, 'product:route:unaudit', 'product:route:unaudit', NULL, @product_item_route_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '变更记录', 3, @product_item_route_page, 7, NULL, NULL, 1, 'product:route:logQuery', 'product:route:logQuery', NULL, @product_item_route_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

-- 页面 5：物料超数控制（直接挂载于 ARCHIVE_ROOT 下，9 项操作）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'MATERIAL_OVERAGE_CONTROL', '物料超数控制', 2, @archive_root, 35, '/business/material/overage-control/list', '/business/material/overage-control/list.vue', 1, NULL, NULL, 'ControlOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @material_overage_control_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @material_overage_control_page, 1, NULL, NULL, 1, 'material:control:query', 'material:control:query', NULL, @material_overage_control_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @material_overage_control_page, 2, NULL, NULL, 1, 'material:control:create', 'material:control:create', NULL, @material_overage_control_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @material_overage_control_page, 3, NULL, NULL, 1, 'material:control:update', 'material:control:update', NULL, @material_overage_control_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @material_overage_control_page, 4, NULL, NULL, 1, 'material:control:delete', 'material:control:delete', NULL, @material_overage_control_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '审核', 3, @material_overage_control_page, 5, NULL, NULL, 1, 'material:control:audit', 'material:control:audit', NULL, @material_overage_control_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '撤消审核', 3, @material_overage_control_page, 6, NULL, NULL, 1, 'material:control:unaudit', 'material:control:unaudit', NULL, @material_overage_control_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @material_overage_control_page, 7, NULL, NULL, 1, 'material:control:import', 'material:control:import', NULL, @material_overage_control_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导出', 3, @material_overage_control_page, 8, NULL, NULL, 1, 'material:control:export', 'material:control:export', NULL, @material_overage_control_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '变更记录', 3, @material_overage_control_page, 9, NULL, NULL, 1, 'material:control:logQuery', 'material:control:logQuery', NULL, @material_overage_control_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
