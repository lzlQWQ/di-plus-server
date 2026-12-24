-- V20261224.06 采购单付款与费用。前置 V20261224.05，已有单据的新增字段保持为空。
ALTER TABLE trade_order
    ADD COLUMN notice MEDIUMTEXT NULL COMMENT '注意事项' AFTER terms_en,
    ADD COLUMN actual_tax_rate DECIMAL(20,8) NULL COMMENT '实收税点（%）' AFTER notice,
    ADD COLUMN cut_date DATE NULL COMMENT '开裁日期' AFTER actual_tax_rate;

CREATE TABLE trade_order_installment (
    id BIGINT UNSIGNED NOT NULL COMMENT '主键',
    order_id BIGINT UNSIGNED NOT NULL COMMENT '采购单主键',
    position_no INT UNSIGNED NOT NULL COMMENT '显示顺序',
    period VARCHAR(100) NULL COMMENT '账期',
    percentage DECIMAL(20,8) NULL COMMENT '比例（%）',
    pay_date DATE NULL COMMENT '付款日期',
    amount DECIMAL(34,8) NULL COMMENT '分期金额',
    remark VARCHAR(500) NULL COMMENT '备注',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_parent (order_id, deleted, position_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='采购单分期付款';

CREATE TABLE trade_order_expense (
    id BIGINT UNSIGNED NOT NULL COMMENT '主键',
    order_id BIGINT UNSIGNED NOT NULL COMMENT '采购单主键',
    position_no INT UNSIGNED NOT NULL COMMENT '显示顺序',
    name VARCHAR(160) NOT NULL COMMENT '费用名称',
    quantity DECIMAL(20,8) NOT NULL COMMENT '数量',
    price DECIMAL(20,8) NOT NULL COMMENT '单价',
    amount DECIMAL(34,8) NOT NULL COMMENT '金额',
    remark VARCHAR(500) NULL COMMENT '备注',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_parent (order_id, deleted, position_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='采购单其他费用';
