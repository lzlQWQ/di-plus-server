-- V20261228.44 面辅料领料通知与配库，前置 V20261228.43。
-- 在停写并核实备份后三表均不存在时执行一次。仅新增表，不改历史库存、流水、角色或权限。
-- DDL 非事务。中断后停止升级，对照版本记录从备份恢复，核实后再执行。
CREATE TABLE notice_document (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    number varchar(32) NOT NULL COMMENT '领料通知单号',
    kind varchar(32) NOT NULL COMMENT '物料类别',
    status varchar(32) NOT NULL COMMENT '通知状态',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    biz_date date NOT NULL COMMENT '开单日期',
    source_type varchar(32) NOT NULL COMMENT '来源类型',
    source_id bigint(20) unsigned NOT NULL COMMENT '生产订单或加工单',
    mps_id bigint(20) unsigned NULL COMMENT '生产制单',
    warehouse_id bigint(20) unsigned NOT NULL COMMENT '发料仓库',
    due_date date NULL COMMENT '需料日期',
    total_quantity decimal(24,8) unsigned NOT NULL COMMENT '通知数量合计',
    remark varchar(500) NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标志',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_notice_number (number),
    KEY idx_notice_page (kind, deleted, status, biz_date, id),
    KEY idx_notice_source (source_id, source_type, deleted, status),
    KEY idx_notice_mps (mps_id, deleted, status),
    KEY idx_notice_warehouse (warehouse_id, deleted, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='面辅料领料通知单';
-- kind：fabric 面料、accessory 辅料。
-- status：DRAFT 草稿、APPROVED 已审核、ALLOCATED 已配库、TRANSFERRED 已转领料、VOID 已作废。
-- source_type：plan 生产订单用料、process 外协加工、material 物料加工。
-- deleted：0 有效、1 已删除。

CREATE TABLE notice_line (
    id bigint(20) unsigned NOT NULL COMMENT '明细主键',
    document_id bigint(20) unsigned NOT NULL COMMENT '所属领料通知单',
    sort_order int unsigned NOT NULL COMMENT '单内行序',
    source_line_id bigint(20) unsigned NULL COMMENT '加工单用料行',
    bom_id bigint(20) unsigned NULL COMMENT '生产订单用料行',
    style_line_id bigint(20) unsigned NULL COMMENT '生产订单款色尺码行',
    material_id bigint(20) unsigned NOT NULL COMMENT '面辅料档案',
    quantity decimal(24,8) unsigned NOT NULL COMMENT '通知数量',
    line_remark varchar(500) NULL COMMENT '明细备注',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_notice_line_sort (document_id, sort_order),
    KEY idx_notice_line_process (source_line_id, document_id),
    KEY idx_notice_line_plan (bom_id, style_line_id, document_id),
    KEY idx_notice_line_material (material_id, document_id),
    CONSTRAINT ck_notice_line_quantity CHECK (quantity > 0),
    CONSTRAINT ck_notice_line_source CHECK (
        (source_line_id IS NOT NULL AND bom_id IS NULL AND style_line_id IS NULL)
        OR (source_line_id IS NULL AND bom_id IS NOT NULL AND style_line_id IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='领料通知用料明细';

CREATE TABLE notice_allocation (
    id bigint(20) unsigned NOT NULL COMMENT '配库主键',
    document_id bigint(20) unsigned NOT NULL COMMENT '所属领料通知单',
    line_id bigint(20) unsigned NOT NULL COMMENT '领料通知明细',
    lot_id bigint(20) unsigned NOT NULL COMMENT '原入库批次',
    quantity decimal(24,8) unsigned NOT NULL COMMENT '配库数量',
    target_kind varchar(32) NULL COMMENT '转出领料单类别',
    target_id bigint(20) unsigned NULL COMMENT '转出领料单',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_notice_line_lot (line_id, lot_id),
    UNIQUE KEY uk_notice_target (target_kind, target_id),
    KEY idx_notice_allocation_doc (document_id, line_id),
    KEY idx_notice_lot_hold (lot_id, target_id, document_id),
    CONSTRAINT ck_notice_allocation_quantity CHECK (quantity > 0),
    CONSTRAINT ck_notice_target_pair CHECK (
        (target_kind IS NULL AND target_id IS NULL) OR (target_kind IS NOT NULL AND target_id IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='领料通知批次配库与转单关联';
-- target_kind：Issue 生产领料、fabricpick 外协领面料、accessorypick 外协领辅料、
-- fabricissue 加工领面料、accessoryissue 加工领辅料。未转出时类别和单号引用均为空。
