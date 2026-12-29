-- W13，预约与装运。仅新建两张自有表，未授权执行。中断后核对表结构及索引再补缺。
CREATE TABLE stock_transport (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `number` varchar(24) NOT NULL COMMENT '调运单号',
    `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门',
    `kind` varchar(24) NOT NULL COMMENT '任务类型',
    `status` varchar(24) NOT NULL COMMENT '流程状态',
    `date` date NOT NULL COMMENT '计划日期',
    `warehouse_id` bigint(20) unsigned DEFAULT NULL COMMENT '成品仓库',
    `destination` varchar(180) NOT NULL COMMENT '作业地点或目的地',
    `reference` varchar(120) DEFAULT NULL COMMENT '预约号、柜号或航班',
    `crew` varchar(120) DEFAULT NULL COMMENT '作业班次与设备',
    `file_id` bigint(20) unsigned DEFAULT NULL COMMENT '空运附件',
    `remark` varchar(500) DEFAULT NULL COMMENT '作业说明',
    `stock_document_id` bigint(20) unsigned DEFAULT NULL COMMENT '已转入库单',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_number (number),
    UNIQUE KEY uk_receipt (stock_document_id),
    KEY idx_transport_status (kind, status, create_time),
    KEY idx_transport_department (department_id, create_time),
    KEY idx_transport_creator (create_by, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='库存管理 · 预约与装运任务';
-- kind 为 BOOKING 预约申请、INBOUND 预约入库、DISPATCH 派工、CABINET 预装柜、AIR 空运、PLAN 发货计划。status 为 DRAFT 草稿、SUBMITTED 已提交、APPROVED 已审核、ASSIGNED 已派工、FINISHED 已完结、CONVERTED 已转入库、VOID 已作废。deleted 为 0 正常或 1 删除。

CREATE TABLE stock_transport_line (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `transport_id` bigint(20) unsigned NOT NULL COMMENT '装运单',
    `source_type` varchar(24) NOT NULL COMMENT '来源类型',
    `source_id` bigint(20) unsigned NOT NULL COMMENT '来源单据或行',
    `source_parent_id` bigint(20) unsigned DEFAULT NULL COMMENT '来源采购单',
    `quantity` decimal(18,6) unsigned NOT NULL COMMENT '本次数量',
    `capacity` int unsigned DEFAULT NULL COMMENT '整箱件数',
    `boxes` int unsigned DEFAULT NULL COMMENT '预计箱数',
    `line_remark` varchar(240) DEFAULT NULL COMMENT '明细备注',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_transport_source (transport_id, source_type, source_id),
    KEY idx_source (source_type, source_id, deleted),
    KEY idx_purchase (source_parent_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='库存管理 · 预约与装运货品行';
-- source_type 为 LOT 成品批次、PROGRESS 报工、SALE 销售出库、PACKING 装箱、FABRIC 面料送货、ACCESSORY 辅料送货、PURCHASE 采购行、ALLOCATE 配货。deleted 为 0 正常或 1 删除。
