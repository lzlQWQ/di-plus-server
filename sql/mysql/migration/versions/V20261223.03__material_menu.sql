SET @menu_id = (SELECT COALESCE(MAX(id),0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'MATERIAL_ROOT', '物料管理', 1, 0, 21, '/business/material', NULL, 1, NULL, NULL, 'AppstoreOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @material_root = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'MATERIAL_CATEGORY', '物料分类', 2, @material_root, 1, '/business/material/category/list', '/business/material/category/list.vue', 1, NULL, NULL, 'ProfileOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @material_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @material_page, 1, NULL, NULL, 1, 'material:category:query', 'material:category:query', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @material_page, 2, NULL, NULL, 1, 'material:category:add', 'material:category:add', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @material_page, 3, NULL, NULL, 1, 'material:category:update', 'material:category:update', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启停', 3, @material_page, 4, NULL, NULL, 1, 'material:category:disabled', 'material:category:disabled', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @material_page, 5, NULL, NULL, 1, 'material:category:delete', 'material:category:delete', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'MATERIAL_RULE', '编码规则', 2, @material_root, 2, '/business/material/rule/list', '/business/material/rule/list.vue', 1, NULL, NULL, 'ProfileOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @material_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @material_page, 1, NULL, NULL, 1, 'material:rule:query', 'material:rule:query', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @material_page, 2, NULL, NULL, 1, 'material:rule:add', 'material:rule:add', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @material_page, 3, NULL, NULL, 1, 'material:rule:update', 'material:rule:update', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启停', 3, @material_page, 4, NULL, NULL, 1, 'material:rule:disabled', 'material:rule:disabled', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @material_page, 5, NULL, NULL, 1, 'material:rule:delete', 'material:rule:delete', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'MATERIAL_CONVERSION', '单位换算', 2, @material_root, 3, '/business/material/conversion/list', '/business/material/conversion/list.vue', 1, NULL, NULL, 'ProfileOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @material_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @material_page, 1, NULL, NULL, 1, 'material:conversion:query', 'material:conversion:query', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @material_page, 2, NULL, NULL, 1, 'material:conversion:add', 'material:conversion:add', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @material_page, 3, NULL, NULL, 1, 'material:conversion:update', 'material:conversion:update', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启停', 3, @material_page, 4, NULL, NULL, 1, 'material:conversion:disabled', 'material:conversion:disabled', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @material_page, 5, NULL, NULL, 1, 'material:conversion:delete', 'material:conversion:delete', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'MATERIAL_ITEM', '面辅料档案', 2, @material_root, 4, '/business/material/item/list', '/business/material/item/list.vue', 1, NULL, NULL, 'ProfileOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @material_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @material_page, 1, NULL, NULL, 1, 'material:item:query', 'material:item:query', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @material_page, 2, NULL, NULL, 1, 'material:item:add', 'material:item:add', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @material_page, 3, NULL, NULL, 1, 'material:item:update', 'material:item:update', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启停', 3, @material_page, 4, NULL, NULL, 1, 'material:item:disabled', 'material:item:disabled', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '删除', 3, @material_page, 5, NULL, NULL, 1, 'material:item:delete', 'material:item:delete', NULL, @material_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
