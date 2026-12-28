-- 生产管理 · 生产制单。前置 V20261228.42，停写备份后确认三表不存在。
-- 一张制单引用一张生产订单，允许按来源行分批。生产行锁和占用校验在业务事务中完成。
-- 验收时检查三表、来源与单头索引、单号唯一性。不回填历史，不记库存，不授予角色权限。
-- DDL 不能整批回滚。执行中断立即停止，核对已建对象和版本记录，恢复备份后重试。
CREATE TABLE mps_order (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    number varchar(32) NOT NULL COMMENT '制单编号',
    status varchar(16) NOT NULL COMMENT '制单状态',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    production_id bigint(20) unsigned NOT NULL COMMENT '来源生产订单',
    production_version int unsigned NOT NULL COMMENT '来源生产订单版本',
    biz_date date NOT NULL COMMENT '开单日期',
    due_date date NOT NULL COMMENT '制单交期',
    total_quantity decimal(24,8) unsigned NOT NULL COMMENT '制单总数量',
    production_remark mediumtext DEFAULT NULL COMMENT '生产说明',
    packing_remark mediumtext DEFAULT NULL COMMENT '包装说明',
    production_data json DEFAULT NULL COMMENT '用料、尺寸、工艺及路线资料',
    remark varchar(1000) DEFAULT NULL COMMENT '备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_mps_number (number),
    KEY idx_mps_production (production_id,deleted,status),
    KEY idx_mps_dept (department_id,deleted,biz_date),
    KEY idx_mps_owner (create_by,deleted,biz_date),
    CONSTRAINT chk_mps_status CHECK (status IN ('DRAFT','APPROVED','VOID')),
    CONSTRAINT chk_mps_total CHECK (total_quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产管理·生产制单';
-- status DRAFT 草稿，APPROVED 已审核，VOID 已作废。草稿和已审核均占来源额度。
-- deleted 0 正常，1 已删除。

CREATE TABLE mps_line (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    order_id bigint(20) unsigned NOT NULL COMMENT '所属制单',
    production_line_id bigint(20) unsigned NOT NULL COMMENT '生产订单行',
    seq int unsigned NOT NULL COMMENT '行序',
    item_id bigint(20) unsigned NOT NULL COMMENT '款号档案',
    item_code varchar(255) DEFAULT NULL COMMENT '款号',
    item_name varchar(300) DEFAULT NULL COMMENT '款名',
    po varchar(255) DEFAULT NULL COMMENT '客户订单号',
    color varchar(255) DEFAULT NULL COMMENT '颜色',
    size_name varchar(255) DEFAULT NULL COMMENT '尺码',
    quantity decimal(24,8) unsigned NOT NULL COMMENT '下达数量',
    line_remark varchar(500) DEFAULT NULL COMMENT '行备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_mps_line_order (order_id,deleted,seq),
    KEY idx_mps_line_source (production_line_id,deleted,order_id),
    CONSTRAINT chk_mps_line_qty CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产管理·制单配码明细';
-- deleted 0 正常，1 已删除。

CREATE TABLE mps_step (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    order_id bigint(20) unsigned NOT NULL COMMENT '所属制单',
    seq int unsigned NOT NULL COMMENT '工序顺序',
    operation_id bigint(20) unsigned NOT NULL COMMENT '工序档案',
    operation_code varchar(255) NOT NULL COMMENT '工序编码',
    operation_name varchar(255) NOT NULL COMMENT '工序名称',
    work_hours decimal(24,8) unsigned DEFAULT NULL COMMENT '工时',
    price decimal(24,8) unsigned DEFAULT NULL COMMENT '工价',
    step_remark varchar(500) DEFAULT NULL COMMENT '工序备注',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_mps_step_order (order_id,deleted,seq),
    KEY idx_mps_step_operation (operation_id,deleted,order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产管理·制单工序';
-- deleted 0 正常，1 已删除。
