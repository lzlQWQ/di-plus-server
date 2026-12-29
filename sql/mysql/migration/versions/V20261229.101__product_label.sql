-- 成品条码打印单。仅创建业务表，不修改原有条码、价格、授权和历史数据。
CREATE TABLE `product_label` (
    `id` bigint(20) unsigned NOT NULL COMMENT '单据主键',
    `department_id` bigint(20) unsigned NOT NULL COMMENT '创建部门',
    `number` varchar(64) NOT NULL COMMENT '打印单号',
    `date` date NOT NULL COMMENT '制单日期',
    `remark` varchar(255) DEFAULT NULL COMMENT '备注',
    `approved` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '审核状态',
    `printed` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '本次审核后已模拟打印',
    `print_count` int unsigned NOT NULL DEFAULT 0 COMMENT '累计模拟打印次数',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '修改人',
    `update_time` datetime DEFAULT NULL COMMENT '修改时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_product_label_number` (`number`),
    KEY `idx_label_department` (`department_id`, `deleted`, `create_time`),
    KEY `idx_label_creator` (`create_by`, `deleted`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='成品管理-条码打印单';
-- approved、printed、deleted 均为 0 否、1 是。

CREATE TABLE `product_label_line` (
    `id` bigint(20) unsigned NOT NULL COMMENT '明细主键',
    `label_id` bigint(20) unsigned NOT NULL COMMENT '打印单主键',
    `sku_id` bigint(20) unsigned NOT NULL COMMENT '来源规格',
    `sku_version` int unsigned NOT NULL COMMENT '选码时的规格版本',
    `barcode` varchar(64) NOT NULL COMMENT '制单时的条码',
    `quantity` int unsigned NOT NULL COMMENT '打印张数',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '修改人',
    `update_time` datetime DEFAULT NULL COMMENT '修改时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_label_line_sku` (`label_id`, `sku_id`),
    KEY `idx_label_sku` (`sku_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='成品管理-条码打印明细';
