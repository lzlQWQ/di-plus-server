-- ============================================================
-- DiPlus 存量库增量建表脚本：字段级权限与用户直接授权
-- 适用对象：已初始化的 di_plus 存量数据库（MySQL 8.x）
-- 执行前请先确认已完成数据库备份，并在目标库中执行。
-- 两张新表初始为空，不自动预置任何角色或个人授权。
-- ============================================================

CREATE TABLE `role_field_permission` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键ID',
  `role_id` bigint(20) unsigned NOT NULL COMMENT '角色ID',
  `resource_code` varchar(64) NOT NULL COMMENT '字段所属业务资源标识',
  `field_code` varchar(64) NOT NULL COMMENT '字段标识',
  `action_type` tinyint unsigned NOT NULL COMMENT '字段动作类型',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除状态',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_field_permission` (`role_id`,`resource_code`,`field_code`,`action_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理模块：角色字段授权';
-- 枚举说明：action_type: 1-查看, 2-修改; deleted: 0-有效, 1-已撤销

CREATE TABLE `user_direct_permission` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键ID',
  `user_id` bigint(20) unsigned NOT NULL COMMENT '用户ID',
  `menu_id` bigint(20) unsigned DEFAULT NULL COMMENT '菜单或操作ID',
  `data_scope_type` int unsigned DEFAULT NULL COMMENT '数据范围业务类型',
  `view_type` int unsigned DEFAULT NULL COMMENT '数据可见范围',
  `department_ids` json DEFAULT NULL COMMENT '指定部门ID列表',
  `resource_code` varchar(64) DEFAULT NULL COMMENT '字段所属业务资源标识',
  `field_code` varchar(64) DEFAULT NULL COMMENT '字段标识',
  `action_type` tinyint unsigned DEFAULT NULL COMMENT '字段动作类型',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除状态',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_direct_permission_menu` (`user_id`,`menu_id`),
  UNIQUE KEY `uk_user_direct_permission_scope` (`user_id`,`data_scope_type`),
  UNIQUE KEY `uk_user_direct_permission_field` (`user_id`,`resource_code`,`field_code`,`action_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='系统管理模块：用户直接授权';
-- 枚举说明：data_scope_type: 1-用户管理; view_type: 0-仅本人, 1-本部门, 2-本部门及以下, 3-指定部门, 10-全部; action_type: 1-查看, 2-修改; deleted: 0-有效, 1-已撤销
