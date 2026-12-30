-- 物料领域单一结构增量。在 V20261229.86 后部署，旧单头和正式档案均不回填。
-- 先核对目标及表名，停写并备份。DDL 自动提交，遇同名表或中断停止，不删表重跑。
-- 两表不对库存、采购或供方表执行 DML。菜单操作、应用及字段授权由独立升级批次处理。
CREATE TABLE material_development_temporary (
    id bigint(20) unsigned NOT NULL COMMENT '临时面料主键',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    temporary_code varchar(18) NOT NULL COMMENT '临时面料编号',
    name varchar(160) NOT NULL COMMENT '临时面料品名',
    category_id bigint(20) unsigned NOT NULL COMMENT '面料分类',
    purchase_unit_id bigint(20) unsigned NOT NULL COMMENT '采购单位',
    process_unit_id bigint(20) unsigned NOT NULL COMMENT '工艺单位',
    spec varchar(100) DEFAULT NULL COMMENT '试制规格',
    composition varchar(200) DEFAULT NULL COMMENT '材质成分',
    gram_weight decimal(22,8) unsigned DEFAULT NULL COMMENT '克重（g/㎡）',
    fabric_width decimal(22,8) unsigned DEFAULT NULL COMMENT '幅宽（cm）',
    colors json DEFAULT NULL COMMENT '面料颜色，按行保存色号、名称和顺序',
    cost_price decimal(22,8) unsigned DEFAULT NULL COMMENT '成本价',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_material_development_temporary_code (temporary_code),
    KEY ix_development_temporary_department (department_id, create_time, id),
    KEY ix_development_temporary_self (create_by, create_time, id),
    KEY ix_development_temporary_category (category_id),
    KEY ix_development_temporary_units (purchase_unit_id, process_unit_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理 待开发临时面料，正式建档后保留原始资料';

CREATE TABLE material_development_line (
    id bigint(20) unsigned NOT NULL COMMENT '开发行主键',
    development_id bigint(20) unsigned NOT NULL COMMENT '面料开发单',
    temporary_id bigint(20) unsigned NOT NULL COMMENT '来源临时面料',
    sort_order int unsigned NOT NULL COMMENT '开单选择顺序',
    quality_state varchar(12) NOT NULL DEFAULT 'PENDING' COMMENT '质量审批状态',
    quality_reason varchar(500) DEFAULT NULL COMMENT '质量驳回原因',
    quality_by bigint(20) unsigned DEFAULT NULL COMMENT '质量通过人',
    quality_time datetime DEFAULT NULL COMMENT '质量通过时间',
    color_state varchar(12) NOT NULL DEFAULT 'PENDING' COMMENT '颜色审批状态',
    color_reason varchar(500) DEFAULT NULL COMMENT '颜色驳回原因',
    color_by bigint(20) unsigned DEFAULT NULL COMMENT '颜色通过人',
    color_time datetime DEFAULT NULL COMMENT '颜色通过时间',
    price_state varchar(12) NOT NULL DEFAULT 'PENDING' COMMENT '价格审批状态',
    price_reason varchar(500) DEFAULT NULL COMMENT '价格驳回原因',
    price_by bigint(20) unsigned DEFAULT NULL COMMENT '价格通过人',
    price_time datetime DEFAULT NULL COMMENT '价格通过时间',
    material_id bigint(20) unsigned DEFAULT NULL COMMENT '正式建档结果',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_material_development_line_source (temporary_id),
    UNIQUE KEY uk_material_development_line_order (development_id, sort_order),
    UNIQUE KEY uk_material_development_line_item (material_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理 面料开发单逐行决策与正式建档关联';
-- quality_state、color_state、price_state 分别为 PENDING 待审、APPROVED 通过、REJECTED 驳回。
-- 每个临时档案限选一次。正式面料主键可空，多个未建档行可并存，不允许复用同一正式档案。
