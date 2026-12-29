-- 开放平台独立记录。按来源应用、业务模块、外部键隔离，不写本地业务单、审批、库存或资金流水。
CREATE TABLE `open_external_record` (
    `id` bigint(20) unsigned NOT NULL COMMENT '外部已办记录主键',
    `account_id` bigint(20) unsigned NOT NULL COMMENT '来源应用专属账号',
    `app_id` varchar(40) NOT NULL COMMENT '来源应用公开标识',
    `kind` varchar(64) NOT NULL COMMENT '业务模块',
    `external_id` varchar(100) NOT NULL COMMENT '来源记录唯一键',
    `source_version` bigint(20) unsigned NOT NULL COMMENT '来源版本',
    `doc_no` varchar(100) NOT NULL COMMENT '来源单号',
    `title` varchar(120) NOT NULL COMMENT '来源标题',
    `completed_at` datetime NOT NULL COMMENT '来源办结时间',
    `reference_no` varchar(100) NOT NULL DEFAULT '' COMMENT '来源关联单号',
    `line_items` json DEFAULT NULL COMMENT '来源项目明细',
    `withdrawn` tinyint(1) unsigned NOT NULL DEFAULT 0 COMMENT '是否已撤回',
    `reason` varchar(200) NOT NULL DEFAULT '' COMMENT '最近一次撤销或恢复原因',
    `last_action` varchar(16) NOT NULL COMMENT '最后受理动作',
    `department_id` bigint(20) unsigned NOT NULL COMMENT '首次接收时经办人所在部门',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '本地乐观锁版本',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_source` (`account_id`,`kind`,`external_id`),
    KEY `idx_module_time` (`kind`,`update_time`,`id`),
    KEY `idx_module_source` (`kind`,`external_id`),
    KEY `idx_module_reference` (`kind`,`reference_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='开放平台外部已办记录';
-- kind 使用已登记业务页面模块 PageModule.name()，仅由应用逐模块授权入口确定。
-- withdrawn：0 有效，1 已撤回。last_action：ADD 新增，EDIT 更正，WITHDRAW 撤销，RESTORE 恢复。
