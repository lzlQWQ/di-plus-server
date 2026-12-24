-- V20261224.12，前置 .11。生产订单独有快照按单头及行号查询，旧订单无须回填。
-- 验收：四表均可按单头和删除标识查询；反审核后编辑不影响款号来源，删除单头联动逻辑删除。
-- 中断时停止服务，恢复迁移前备份，复核版本后重试。

CREATE TABLE trade_order_bom (
    id BIGINT UNSIGNED NOT NULL COMMENT '主键',
    order_id BIGINT UNSIGNED NOT NULL COMMENT '生产订单主键',
    position_no INT UNSIGNED NOT NULL COMMENT '显示顺序',
    item_id BIGINT UNSIGNED NOT NULL COMMENT '款号',
    item_code VARCHAR(160) NULL COMMENT '款号编码',
    material_id BIGINT UNSIGNED NOT NULL COMMENT '物料',
    material_code VARCHAR(160) NULL COMMENT '物料编码',
    material_name VARCHAR(240) NULL COMMENT '物料名称',
    accessory_flag TINYINT UNSIGNED NULL COMMENT '是否辅料',
    source_version INT UNSIGNED NULL COMMENT '物料版本',
    usage_name VARCHAR(120) NULL COMMENT '使用部位',
    spec_name VARCHAR(160) NULL COMMENT '物料规格',
    color_number VARCHAR(160) NULL COMMENT '物料色号',
    style_color VARCHAR(160) NULL COMMENT '款色',
    style_size VARCHAR(100) NULL COMMENT '款码',
    po VARCHAR(120) NULL COMMENT 'PO',
    unit_name VARCHAR(100) NULL COMMENT '用量单位',
    quantity DECIMAL(20,8) NOT NULL COMMENT '单耗',
    loss_rate DECIMAL(20,8) NULL COMMENT '损耗率（%）',
    price DECIMAL(20,8) NULL COMMENT '单价',
    remark VARCHAR(500) NULL COMMENT '备注',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_parent (order_id, deleted, position_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产订单物料清单';

CREATE TABLE trade_order_measurement (
    id BIGINT UNSIGNED NOT NULL COMMENT '主键',
    order_id BIGINT UNSIGNED NOT NULL COMMENT '生产订单主键',
    position_no INT UNSIGNED NOT NULL COMMENT '显示顺序',
    item_id BIGINT UNSIGNED NOT NULL COMMENT '款号',
    item_code VARCHAR(160) NULL COMMENT '款号编码',
    measure_position VARCHAR(100) NOT NULL COMMENT '测量部位',
    measure_method VARCHAR(500) NULL COMMENT '测量方法',
    size_code VARCHAR(80) NULL COMMENT '款码编码',
    measure_value DECIMAL(20,8) NOT NULL COMMENT '尺寸（cm）',
    tolerance DECIMAL(20,8) NULL COMMENT '允差（cm）',
    remark VARCHAR(500) NULL COMMENT '备注',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_parent (order_id, deleted, position_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产订单尺寸表';

CREATE TABLE trade_order_ratio_plan (
    id BIGINT UNSIGNED NOT NULL COMMENT '主键',
    order_id BIGINT UNSIGNED NOT NULL COMMENT '生产订单主键',
    position_no INT UNSIGNED NOT NULL COMMENT '显示顺序',
    item_id BIGINT UNSIGNED NOT NULL COMMENT '款号',
    item_code VARCHAR(160) NULL COMMENT '款号编码',
    plan_name VARCHAR(100) NOT NULL COMMENT '方案名称',
    po VARCHAR(120) NULL COMMENT 'PO',
    color VARCHAR(160) NULL COMMENT '颜色',
    size_name VARCHAR(100) NOT NULL COMMENT '尺码',
    ratio_value DECIMAL(20,8) NOT NULL COMMENT '配比',
    planned_qty INT UNSIGNED NULL COMMENT '预下总数',
    pack_count INT UNSIGNED NULL COMMENT '包数',
    remark VARCHAR(500) NULL COMMENT '备注',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_parent (order_id, deleted, position_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产订单配比方案';

CREATE TABLE trade_order_milestone (
    id BIGINT UNSIGNED NOT NULL COMMENT '主键',
    order_id BIGINT UNSIGNED NOT NULL COMMENT '生产订单主键',
    position_no INT UNSIGNED NOT NULL COMMENT '显示顺序',
    node_name VARCHAR(100) NOT NULL COMMENT '节点名称',
    planned_date DATE NOT NULL COMMENT '计划日期',
    actual_date DATE NULL COMMENT '实际日期',
    remark VARCHAR(500) NULL COMMENT '备注',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_parent (order_id, deleted, position_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='生产订单周期节点';
