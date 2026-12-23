-- 只追加操作，不向任何用户、角色分配权限。页面缺失或不唯一时停止。
SET @product_page = (SELECT id FROM menu WHERE menu_no='PRODUCT_ITEM' AND menu_type=2 AND deleted=0);
SET @menu_id = (SELECT COALESCE(MAX(id), 0) + 1 FROM menu);
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新增字典选项', 3, @product_page, 10, NULL, NULL, 1, 'product:item:option:add', 'product:item:option:add', NULL, @product_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
