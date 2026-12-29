-- V20261229.48 品质管理。仅在没有同名表时首次执行，不分配角色或应用授权。
-- 结构核对后登记版本，若中断先核对实际表和索引，不可重复执行。恢复须从升级前备份验证。
CREATE TABLE `quality_criterion` (
    `id` bigint(20) unsigned NOT NULL COMMENT '参数主键',
    `kind` varchar(12) NOT NULL COMMENT '检验参数类型',
    `parent_id` bigint(20) unsigned DEFAULT NULL COMMENT '所属上级检验参数',
    `name` varchar(64) NOT NULL COMMENT '名称',
    `name_en` varchar(100) DEFAULT NULL COMMENT '英文名称',
    `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '同级顺序',
    `accepted` tinyint unsigned DEFAULT NULL COMMENT '是否为合格级别',
    `remark` varchar(500) DEFAULT NULL COMMENT '备注',
    `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否停用',
    `parent_key` bigint(20) unsigned GENERATED ALWAYS AS (COALESCE(`parent_id`, 0)) STORED COMMENT '同级名称唯一性分组',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否删除',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_criterion_parent_name` (`kind`, `parent_key`, `name`),
    KEY `idx_criterion_children` (`parent_id`, `disabled_flag`, `deleted`, `sort_order`, `id`),
    KEY `idx_criterion_selection` (`kind`, `disabled_flag`, `deleted`, `sort_order`, `id`),
    CONSTRAINT `ck_criterion_level` CHECK ((`kind` = 'LEVEL') = (`accepted` IS NOT NULL)),
    CONSTRAINT `ck_criterion_parent` CHECK ((`kind` IN ('CATEGORY','CRAFT')) = (`parent_id` IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='品质管理 检验项目、级别值域及工艺检验不良定义';
-- kind：CATEGORY 项目类别、ITEM 检验项目、LEVEL 级别值域、CRAFT 工艺节点、CONTENT 检验内容、BAD 不良定义。
-- accepted：1 合格、0 不合格、NULL 非级别。disabled_flag：1 停用、0 启用。deleted：1 已删除、0 未删除。
