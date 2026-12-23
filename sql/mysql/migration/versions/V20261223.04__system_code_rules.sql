-- 旧规则仅作归档，保留历史编码、流水和授权记录，不再参与发号。
RENAME TABLE material_rule TO archived_material_rule;
UPDATE menu SET visible_flag=0,disabled_flag=1,deleted=1,update_time=CURRENT_TIMESTAMP
 WHERE menu_no='MATERIAL_RULE' OR LEFT(api_perms,14)='material:rule:';
ALTER TABLE `product_item` ADD COLUMN `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成' AFTER `code`;
ALTER TABLE `product_brand` ADD COLUMN `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成' AFTER `code`;
ALTER TABLE `product_category` ADD COLUMN `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成' AFTER `code`;
ALTER TABLE `product_color_category` ADD COLUMN `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成' AFTER `code`;
ALTER TABLE `product_color` ADD COLUMN `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成' AFTER `code`;
ALTER TABLE `product_size_group` ADD COLUMN `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成' AFTER `code`;
ALTER TABLE `product_size` ADD COLUMN `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成' AFTER `code`;
ALTER TABLE `material_category` ADD COLUMN `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成' AFTER `code`;
ALTER TABLE `material_item` ADD COLUMN `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '编码由系统生成' AFTER `code`;
UPDATE material_item SET auto_code=1;

-- 只隐藏序列号，保留原定义、记录和权限。
UPDATE menu SET visible_flag=0 WHERE menu_no='SUPPORT_SERIAL_NUMBER' AND deleted=0;
SET @support_root = (SELECT id FROM menu WHERE menu_no='SUPPORT_ROOT' AND deleted=0);
SET @menu_id = (SELECT COALESCE(MAX(id),0) FROM menu);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'SUPPORT_BIZ_NO', '通用单号', 2, @support_root, 1, '/support/biz-no/list', '/support/biz-no/list.vue', 1, NULL, NULL, 'NumberOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = @menu_id;
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @biz_page, 1, NULL, NULL, 1, 'support:bizNo:query', 'support:bizNo:query', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='PRODUCT_ITEM' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'product:item:import', 'product:item:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='PRODUCT_BRAND' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'product:brand:import', 'product:brand:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='PRODUCT_CATEGORY' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'product:category:import', 'product:category:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='PRODUCT_COLOR' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'product:color:import', 'product:color:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='PRODUCT_SIZE_GROUP' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'product:sizeGroup:import', 'product:sizeGroup:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='MATERIAL_CATEGORY' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'material:category:import', 'material:category:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @biz_page = (SELECT id FROM menu WHERE menu_no='MATERIAL_ITEM' AND deleted=0);
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @biz_page, 90, NULL, NULL, 1, 'material:item:import', 'material:item:import', NULL, @biz_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
