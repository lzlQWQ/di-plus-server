-- 品质管理 · 成品检验与复检。依赖 V20261228.61，停写备份并确认两表不存在后执行。
-- 不回填历史，不调整收货或库存。失败须停写核对表结构及版本，恢复备份后重试。
-- 验收检查单号、引用索引、状态和数量约束，业务事务持有制单锁，串行校验复检引用。
CREATE TABLE finished_inspection (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    number varchar(32) NOT NULL COMMENT '单号',
    status varchar(16) NOT NULL COMMENT '状态',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    biz_date date NOT NULL COMMENT '送检日期',
    mps_id bigint(20) unsigned NOT NULL COMMENT '生产制单',
    mps_line_id bigint(20) unsigned NOT NULL COMMENT '制单配码',
    mps_no varchar(32) NOT NULL COMMENT '制单号',
    production_no varchar(64) NOT NULL COMMENT '生产订单号',
    item_code varchar(255) DEFAULT NULL COMMENT '款号',
    item_name varchar(255) DEFAULT NULL COMMENT '款名',
    po varchar(255) DEFAULT NULL COMMENT 'PO',
    color varchar(255) DEFAULT NULL COMMENT '颜色',
    size_name varchar(255) DEFAULT NULL COMMENT '尺码',
    line_quantity decimal(24,8) unsigned NOT NULL COMMENT '配码件数',
    inspection_qty int unsigned NOT NULL COMMENT '送检件数',
    bad_qty int unsigned NOT NULL COMMENT '不良件数',
    good_qty int unsigned NOT NULL COMMENT '合格件数',
    passed tinyint unsigned NOT NULL COMMENT '检验合格',
    parent_id bigint(20) unsigned DEFAULT NULL COMMENT '原检验单',
    plan_id bigint(20) unsigned DEFAULT NULL COMMENT '检验方案',
    defect varchar(1000) DEFAULT NULL COMMENT '缺陷说明',
    defect_images varchar(200) DEFAULT NULL COMMENT '缺陷图片',
    remark varchar(1000) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_finished_number (number),
    KEY idx_finished_source (mps_id,deleted,status),
    KEY idx_finished_parent (parent_id,deleted,status),
    KEY idx_finished_department (department_id,deleted,biz_date),
    KEY idx_finished_owner (create_by,deleted,biz_date),
    CONSTRAINT chk_finished_status CHECK (status IN ('DRAFT','APPROVED','VOID')),
    CONSTRAINT chk_finished_quantity CHECK (inspection_qty > 0 AND inspection_qty <= line_quantity
        AND good_qty + bad_qty = inspection_qty)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='品质管理·成品检验单';
-- status DRAFT 草稿、APPROVED 已审核、VOID 已作废。passed 0 不合格、1 合格。
-- deleted 0 正常、1 已删除。

CREATE TABLE finished_inspection_line (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    inspection_id bigint(20) unsigned NOT NULL COMMENT '检验单',
    seq int unsigned NOT NULL COMMENT '行号',
    source_key varchar(40) NOT NULL COMMENT '技术项目键',
    kind varchar(16) NOT NULL COMMENT '检验类别',
    label mediumtext NOT NULL COMMENT '检验项目',
    standard mediumtext DEFAULT NULL COMMENT '检验标准',
    tolerance decimal(24,8) unsigned DEFAULT NULL COMMENT '尺寸公差',
    actual decimal(24,8) unsigned DEFAULT NULL COMMENT '实测尺寸',
    qualified tinyint unsigned NOT NULL COMMENT '项目合格',
    note varchar(500) DEFAULT NULL COMMENT '检验说明',
    material_id bigint(20) unsigned DEFAULT NULL COMMENT '物料',
    accessory_flag tinyint unsigned DEFAULT NULL COMMENT '辅料标志',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_finished_line (inspection_id,source_key),
    CONSTRAINT chk_finished_kind CHECK (kind IN ('SIZE','MATERIAL','CRAFT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='品质管理·检验项目';
-- kind SIZE 尺寸、MATERIAL 用料、CRAFT 工艺。qualified 0 不合格、1 合格。accessory_flag 0 面料、1 辅料。
-- deleted 0 正常、1 已删除。
