-- 客户档案领域 · 页面与操作权限（1 页面、18 项客户档案操作 + 1 项加工厂生成客户操作，不预授 role_menu）
-- 作者：lzl
-- 升级前先核对 PARTNER_FACTORY 及其所属有效目录各唯一有效，且 CUSTOMER_ARCHIVE 与全部 19 条新增操作的 api_perms/web_perms 全局无重复；
-- 任一核验失败立即中断升级。执行期间暂停菜单写入，所有按钮 parent_id 与 context_menu_id 一致。

DROP PROCEDURE IF EXISTS `di_plus_check_customer_menus_20261223_19`;
DELIMITER $$
CREATE PROCEDURE `di_plus_check_customer_menus_20261223_19`()
BEGIN
    IF (SELECT COUNT(*) FROM `menu` WHERE `menu_no` = 'PARTNER_FACTORY' AND `menu_type` = 2 AND `deleted` = 0) <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Missing or duplicate active menu PARTNER_FACTORY';
    END IF;
    IF (
        SELECT COUNT(*)
        FROM `menu` AS `root`
        INNER JOIN `menu` AS `factory` ON `factory`.`parent_id` = `root`.`id`
        WHERE `factory`.`menu_no` = 'PARTNER_FACTORY'
          AND `factory`.`menu_type` = 2
          AND `factory`.`deleted` = 0
          AND `root`.`menu_type` = 1
          AND `root`.`deleted` = 0
    ) <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Missing or invalid active parent directory for PARTNER_FACTORY';
    END IF;
    IF EXISTS (
        SELECT 1 FROM `menu`
        WHERE `menu_no` = 'CUSTOMER_ARCHIVE'
          OR `api_perms` IN (
              'customer:archive:query', 'customer:archive:create', 'customer:archive:update',
              'customer:archive:enable', 'customer:archive:disable',
              'customer:archive:approve', 'customer:archive:revoke',
              'customer:archive:financeApprove', 'customer:archive:financeRevoke',
              'customer:archive:up', 'customer:archive:down',
              'customer:archive:import', 'customer:archive:export',
              'customer:archive:translationExport', 'customer:archive:translationImport',
              'customer:archive:logQuery', 'customer:archive:settings', 'customer:archive:manual',
              'partner:factory:genCustomer'
          )
          OR `web_perms` IN (
              'customer:archive:query', 'customer:archive:create', 'customer:archive:update',
              'customer:archive:enable', 'customer:archive:disable',
              'customer:archive:approve', 'customer:archive:revoke',
              'customer:archive:financeApprove', 'customer:archive:financeRevoke',
              'customer:archive:up', 'customer:archive:down',
              'customer:archive:import', 'customer:archive:export',
              'customer:archive:translationExport', 'customer:archive:translationImport',
              'customer:archive:logQuery', 'customer:archive:settings', 'customer:archive:manual',
              'partner:factory:genCustomer'
          )
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Duplicate CUSTOMER_ARCHIVE menu or customer/genCustomer permissions detected';
    END IF;
END$$
DELIMITER ;
CALL `di_plus_check_customer_menus_20261223_19`();
DROP PROCEDURE `di_plus_check_customer_menus_20261223_19`;

SET @partner_factory = (SELECT `id` FROM `menu` WHERE `menu_no` = 'PARTNER_FACTORY' AND `menu_type` = 2 AND `deleted` = 0);
SET @partner_root = (
    SELECT `root`.`id`
    FROM `menu` AS `root`
    INNER JOIN `menu` AS `factory` ON `factory`.`parent_id` = `root`.`id`
    WHERE `factory`.`id` = @partner_factory
      AND `root`.`menu_type` = 1
      AND `root`.`deleted` = 0
);
SET @menu_id = (SELECT COALESCE(MAX(`id`), 0) FROM `menu`);

-- 页面：客户档案（挂在 PARTNER_FACTORY 所属目录下，18 项操作）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, 'CUSTOMER_ARCHIVE', '客户档案', 2, @partner_root, 5, '/business/customer/list', '/business/customer/list.vue', 1, NULL, NULL, 'ContactsOutlined', NULL, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
SET @customer_page = @menu_id;

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '查询', 3, @customer_page, 1, NULL, NULL, 1, 'customer:archive:query', 'customer:archive:query', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '新建', 3, @customer_page, 2, NULL, NULL, 1, 'customer:archive:create', 'customer:archive:create', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '编辑', 3, @customer_page, 3, NULL, NULL, 1, 'customer:archive:update', 'customer:archive:update', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '启用', 3, @customer_page, 4, NULL, NULL, 1, 'customer:archive:enable', 'customer:archive:enable', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '停用', 3, @customer_page, 5, NULL, NULL, 1, 'customer:archive:disable', 'customer:archive:disable', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '审核', 3, @customer_page, 6, NULL, NULL, 1, 'customer:archive:approve', 'customer:archive:approve', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '撤审', 3, @customer_page, 7, NULL, NULL, 1, 'customer:archive:revoke', 'customer:archive:revoke', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '财务审核', 3, @customer_page, 8, NULL, NULL, 1, 'customer:archive:financeApprove', 'customer:archive:financeApprove', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '撤销财务审核', 3, @customer_page, 9, NULL, NULL, 1, 'customer:archive:financeRevoke', 'customer:archive:financeRevoke', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '上移', 3, @customer_page, 10, NULL, NULL, 1, 'customer:archive:up', 'customer:archive:up', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '下移', 3, @customer_page, 11, NULL, NULL, 1, 'customer:archive:down', 'customer:archive:down', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导入', 3, @customer_page, 12, NULL, NULL, 1, 'customer:archive:import', 'customer:archive:import', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '导出', 3, @customer_page, 13, NULL, NULL, 1, 'customer:archive:export', 'customer:archive:export', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '多语言导出', 3, @customer_page, 14, NULL, NULL, 1, 'customer:archive:translationExport', 'customer:archive:translationExport', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '多语言导入', 3, @customer_page, 15, NULL, NULL, 1, 'customer:archive:translationImport', 'customer:archive:translationImport', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '变更记录', 3, @customer_page, 16, NULL, NULL, 1, 'customer:archive:logQuery', 'customer:archive:logQuery', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '列表设置', 3, @customer_page, 17, NULL, NULL, 1, 'customer:archive:settings', 'customer:archive:settings', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '操作手册', 3, @customer_page, 18, NULL, NULL, 1, 'customer:archive:manual', 'customer:archive:manual', NULL, @customer_page, 0, NULL, 0, 1, 0, NULL, 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);

-- 加工厂档案补充操作：生成客户（B02，挂在 PARTNER_FACTORY 页面下）
SET @menu_id = @menu_id + 1;
INSERT INTO `menu` (`id`, `menu_no`, `menu_name`, `menu_type`, `parent_id`, `sort`, `path`, `component`, `perms_type`, `api_perms`, `web_perms`, `icon`, `context_menu_id`, `frame_flag`, `frame_url`, `cache_flag`, `visible_flag`, `disabled_flag`, `remark`, `deleted`, `create_by`, `create_time`, `update_by`, `update_time`)
VALUES (@menu_id, '', '生成客户', 3, @partner_factory, 29, NULL, NULL, 1, 'partner:factory:genCustomer', 'partner:factory:genCustomer', NULL, @partner_factory, 0, NULL, 0, 1, 0, '加工厂生成客户及双向绑定操作权', 0, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP);
