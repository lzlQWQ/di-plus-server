-- ============================================================
-- DiPlus 存量库菜单增量脚本：字段级权限管理操作
-- 执行前请先完成备份，暂停其他菜单写入，并核实：
--   1. 用户管理页面（menu_no = 'USER'）基线 ID 为 4；
--   2. 角色管理页面（menu_no = 'ROLE'）基线 ID 为 7；
--   3. 尚未登记权限码 system:user:permission:update、system:role:field:update。
-- 须在同一数据库连接中顺序执行；不插入 role_menu，由管理员后续手工授权。
-- 若中途中断，请核对已生效语句后再补齐未执行项，切勿整份重复执行。
-- ============================================================

SET @menu_id = (SELECT COALESCE(MAX(id), 0) FROM `menu`);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '个人授权', 3, 4, 11, NULL, NULL, 1, 'system:user:permission:update', 'system:user:permission:update', NULL, 4, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-12-21 00:00:00', 1, '2026-12-21 00:00:00');

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '字段权限', 3, 7, 2, NULL, NULL, 1, 'system:role:field:update', 'system:role:field:update', NULL, 7, 0, NULL, 0, 1, 0, NULL, 0, 1, '2026-12-21 00:00:00', 1, '2026-12-21 00:00:00');
