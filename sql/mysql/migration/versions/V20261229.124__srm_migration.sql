-- 在各公司业务库独立执行，来源与目标均不跨库。仅首次应用，重复执行应在建表时报错。
CREATE TABLE `partner_srm_migration` (
    `id` bigint(20) unsigned NOT NULL COMMENT '批次主键',
    `batch_no` varchar(64) NOT NULL COMMENT '外部来源批次号',
    `source_system` varchar(16) NOT NULL COMMENT '来源系统',
    `object_type` varchar(24) NOT NULL COMMENT '迁移对象',
    `template_version` varchar(16) NOT NULL COMMENT '预检模板版本',
    `cutoff_time` datetime NOT NULL COMMENT '增量截止点',
    `state` varchar(16) NOT NULL COMMENT '批次状态',
    `total_count` int unsigned NOT NULL COMMENT '源记录数',
    `success_count` int unsigned NOT NULL COMMENT '已确认行数',
    `skip_count` int unsigned NOT NULL COMMENT '明确跳过行数',
    `fail_count` int unsigned NOT NULL COMMENT '未解决异常行数',
    `department_id` bigint(20) unsigned NOT NULL COMMENT '登记部门',
    `request_digest` char(64) NOT NULL COMMENT '请求摘要',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '预检版本',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_batch_no` (`batch_no`),
    KEY `idx_creator` (`create_by`,`create_time`),
    KEY `idx_department` (`department_id`,`create_time`),
    KEY `idx_source` (`source_system`,`object_type`,`cutoff_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位 SRM 历史迁移及只读对账批次';
-- source_system WEAVER 泛微、YIZHI 旧衣智。state CHECKED 已预检、IMPORTED 已确认。
-- object_type CATEGORY 分类、PERSON 人员、SUPPLIER 供应商、FACTORY 加工厂、ACCOUNT 账户、RELATION 组合、MATERIAL 物料、SCORE 评分、HISTORY 历史凭据、RECONCILE 旧衣智对账。

CREATE TABLE `partner_srm_migration_line` (
    `id` bigint(20) unsigned NOT NULL COMMENT '迁移行主键',
    `batch_id` bigint(20) unsigned NOT NULL COMMENT '所属批次',
    `line_no` int unsigned NOT NULL COMMENT '源行序号',
    `source_system` varchar(16) NOT NULL COMMENT '源系统',
    `object_type` varchar(24) NOT NULL COMMENT '迁移对象',
    `source_id` varchar(128) DEFAULT NULL COMMENT '源业务主键',
    `source_time` datetime DEFAULT NULL COMMENT '源更新时间',
    `source` json NOT NULL COMMENT '原始来源字段与证据编号',
    `resolved_id` bigint(20) unsigned DEFAULT NULL COMMENT '核准目标主键',
    `target_version` int unsigned DEFAULT NULL COMMENT '核准时目标版本',
    `result` varchar(16) NOT NULL COMMENT '处理结果',
    `difference` varchar(500) NOT NULL COMMENT '逐行差异及异常',
    `reason` varchar(500) DEFAULT NULL COMMENT '人工跳过说明',
    `pending_sync` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '只读待同步提示',
    `invoice_ability` varchar(16) DEFAULT NULL COMMENT '按来源凭证核对后的开票能力',
    `accepted` tinyint unsigned DEFAULT NULL COMMENT '仅成功的源版本参与唯一约束',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_batch_line` (`batch_id`,`line_no`),
    UNIQUE KEY `uk_source` (`source_system`,`object_type`,`source_id`,`accepted`,`source_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位 SRM 迁移来源、成功映射与差异明细';
-- source_system、object_type 同批次。accepted 1 已导入，NULL 尚未导入。
-- result READY 可导入、SUCCESS 已确认、SKIPPED 已跳过、FAILED 预检异常。
-- invoice_ability YES 可开票、NO 不可开票、UNKNOWN 待确认。
