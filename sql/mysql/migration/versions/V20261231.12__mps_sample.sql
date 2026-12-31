-- 主线 V20261231.12。依赖 V20261231.11。执行前核对 sql/mysql/README.md 的制单样衣账升级及恢复步骤。
-- 停写、备份并确认两处新增结构均不存在。MySQL DDL 隐式提交，部分执行后停止，不得直接重放。
-- 新账不从样衣仓、样单借还或原库存单按名称猜测来源，不补写历史库存。
CREATE TABLE mps_sample (
    id bigint(20) unsigned NOT NULL COMMENT '借还单主键',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    number varchar(64) NOT NULL COMMENT '制单样衣单号',
    kind varchar(16) NOT NULL COMMENT '借还类型',
    status varchar(16) NOT NULL COMMENT '审核状态',
    biz_date date NOT NULL COMMENT '业务日期',
    purpose varchar(16) NOT NULL COMMENT '用途',
    inspection varchar(16) DEFAULT NULL COMMENT '送检类型',
    employee_id bigint(20) unsigned NOT NULL COMMENT '借还人员',
    warehouse_id bigint(20) unsigned NOT NULL COMMENT '业务仓库',
    lot_id bigint(20) unsigned NOT NULL COMMENT '原成品批次',
    mps_line_id bigint(20) unsigned NOT NULL COMMENT '生产制单配码行',
    style_id bigint(20) unsigned NOT NULL COMMENT '成品款号',
    sku_id bigint(20) unsigned NOT NULL COMMENT '成品规格',
    bin_id bigint(20) unsigned DEFAULT NULL COMMENT '原库位',
    po varchar(255) DEFAULT NULL COMMENT '原订单PO',
    color varchar(255) NOT NULL COMMENT '成品颜色',
    size_name varchar(255) NOT NULL COMMENT '成品尺码',
    quantity decimal(12,0) unsigned NOT NULL COMMENT '本次件数',
    returned_quantity decimal(12,0) unsigned NOT NULL DEFAULT 0 COMMENT '借出单累计已审核归还件数',
    source_id bigint(20) unsigned DEFAULT NULL COMMENT '原借出单',
    stock_id bigint(20) unsigned DEFAULT NULL COMMENT '当前已过账库存单',
    stock_version int unsigned DEFAULT NULL COMMENT '当前库存单过账后的版本',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标志',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_mps_sample_number (number),
    UNIQUE KEY uk_mps_sample_stock (stock_id),
    KEY idx_mps_sample_source (source_id, deleted, status),
    KEY idx_mps_sample_department (department_id, deleted, create_time, id),
    KEY idx_mps_sample_creator (create_by, deleted, create_time, id),
    CONSTRAINT chk_mps_sample_kind CHECK ((kind='LOAN' AND source_id IS NULL)
        OR (kind='RETURN' AND source_id IS NOT NULL AND source_id<>id AND returned_quantity=0)),
    CONSTRAINT chk_mps_sample_quantity CHECK (quantity>0 AND returned_quantity<=quantity),
    CONSTRAINT chk_mps_sample_status CHECK ((status='DRAFT' AND stock_id IS NULL AND stock_version IS NULL AND returned_quantity=0)
        OR (status='APPROVED' AND stock_id IS NOT NULL AND stock_version IS NOT NULL AND deleted=0)),
    CONSTRAINT chk_mps_sample_purpose CHECK ((purpose='PHOTO' AND inspection IS NULL)
        OR (purpose='INSPECTION' AND (inspection IS NULL OR inspection IN ('INTERNAL','EXTERNAL','HQ')))),
    CONSTRAINT chk_mps_sample_deleted CHECK (deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产管理·制单样衣借还单';
-- kind 为 LOAN 借出、RETURN 归还。status 为 DRAFT 草稿、APPROVED 已审核并过账。
-- purpose 为 PHOTO 拍照、INSPECTION 送检。inspection 为 INTERNAL 内检、EXTERNAL 外检、HQ 总部检测，允许未指定。
-- deleted 为 0 正常、1 已删除。已冲销单退回草稿，已作废的库存单继续保留原样衣单主键。
-- 原库存单由 stock_document 主键锁定，按原借还单版本单次办理，不新增库存单索引。
ALTER TABLE stock_document
    ADD COLUMN mps_sample_id bigint(20) unsigned DEFAULT NULL COMMENT '制单样衣借还来源单' AFTER target_warehouse_id,
    ADD CONSTRAINT chk_stock_mps_sample_kind CHECK (mps_sample_id IS NULL OR kind IN ('otherout','otherin'));
