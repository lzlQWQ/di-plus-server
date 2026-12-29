-- 开放应用单条业务记录与外部来源的绑定。仅保留最近一次成功版本的请求摘要。
-- 同一应用的账号与执行人须与首次写入一致，供方外部档案额外限制来源标识至 100 位。
-- 新增先在事务内锁定来源键，本地 ID 在业务创建完成时补齐，任何失败均回滚。
CREATE TABLE `open_source` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `app_id` bigint(20) unsigned NOT NULL COMMENT '开放应用主键',
  `account_id` bigint(20) unsigned NOT NULL COMMENT '应用专用账号',
  `actor_id` bigint(20) unsigned NOT NULL COMMENT '实际执行人',
  `resource_key` varchar(256) NOT NULL COMMENT '已授权的标准资源路径',
  `external_id` varchar(128) NOT NULL COMMENT '应用内区分大小写的外部业务标识',
  `local_id` bigint(20) unsigned DEFAULT NULL COMMENT '本地业务主键',
  `source_version` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '最近成功的外部版本',
  `source_hash` binary(32) NOT NULL COMMENT '请求方法、资源路径及原始正文的摘要',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_open_source_external` (`app_id`, `resource_key`, `external_id`),
  UNIQUE KEY `uk_open_source_local` (`app_id`, `resource_key`, `local_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='开放应用外部业务标识与版本';
