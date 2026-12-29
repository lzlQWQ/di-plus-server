-- W10 W15，空表初始化。仅适用尚未建表的部署，不回填、不授权。
-- 如果中断，先比对已建表字段和索引，只补建缺失表，禁止重复执行整份脚本。数量调整和冲销允许负值。
CREATE TABLE piece_stock (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    number varchar(18) NOT NULL COMMENT '专账单号',
    kind varchar(24) NOT NULL COMMENT '业务类型',
    status varchar(16) NOT NULL COMMENT '状态',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    ticket_id bigint(20) unsigned NOT NULL COMMENT '工票',
    ticket_version int unsigned NOT NULL COMMENT '工票版本',
    mps_line_id bigint(20) unsigned NOT NULL COMMENT '配码行',
    warehouse_id bigint(20) unsigned NOT NULL COMMENT '仓库',
    target_warehouse_id bigint(20) unsigned DEFAULT NULL COMMENT '调入仓',
    source_id bigint(20) unsigned DEFAULT NULL COMMENT '原入库单',
    factory_id bigint(20) unsigned DEFAULT NULL COMMENT '委外加工厂',
    quantity int NOT NULL COMMENT '业务件数',
    book_qty int unsigned NOT NULL COMMENT '账面件数',
    flow_count int unsigned NOT NULL COMMENT '盘点时流水条数',
    delta_qty int NOT NULL COMMENT '收发变动',
    remark varchar(300) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_piece_number (number),
    KEY idx_piece_ticket (ticket_id, status),
    KEY idx_piece_mps_line (mps_line_id, status),
    KEY idx_piece_dept (department_id, create_time),
    KEY idx_piece_creator (create_by, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='仓储管理·裁片与半成品单据';
-- kind semiIn 半成品入库、semiOut 半成品出库、semiTransfer 半成品调拨、semiCount 半成品盘点、semiAdjust 半成品调整、cutIn 裁片入库、cutOut 裁片出库、cutReturn 裁片红单退仓、cutTransfer 裁片调拨、cutIssue 委外领裁片
-- status DRAFT 草稿、APPROVED 已审核、POSTED 已过账、REVERSED 已冲销、VOID 已作废
-- deleted 0 有效、1 已删除

CREATE TABLE piece_stock_flow (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    document_id bigint(20) unsigned NOT NULL COMMENT '业务单据',
    ticket_id bigint(20) unsigned NOT NULL COMMENT '工票',
    warehouse_id bigint(20) unsigned NOT NULL COMMENT '仓库',
    reversal tinyint unsigned NOT NULL COMMENT '是否冲销',
    delta_qty int NOT NULL COMMENT '收发变动',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_piece_leg (document_id, warehouse_id, reversal),
    KEY idx_piece_card (ticket_id, warehouse_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='仓储管理·裁片与半成品有向流水';
-- reversal 0 过账、1 冲销
-- deleted 0 有效、1 已删除
