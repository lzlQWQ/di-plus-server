-- 同一物料、规格、色号、单位、供应商、币种、门槛与生效日只允许一条有效记录。
-- 仅审核状态参加唯一性约束，草稿和停用版本保留原值。
CREATE TABLE material_pricing (
    id BIGINT(20) UNSIGNED NOT NULL COMMENT '主键',
    material_id BIGINT(20) UNSIGNED NOT NULL COMMENT '物料档案',
    supplier_id BIGINT(20) UNSIGNED NULL COMMENT '供应商，损耗档次为空',
    currency_id BIGINT(20) UNSIGNED NULL COMMENT '币种，空仅匹配空币种',
    unit_name VARCHAR(32) NOT NULL COMMENT '计量单位',
    spec VARCHAR(128) NOT NULL DEFAULT '' COMMENT '规格，空为通用',
    color_code VARCHAR(64) NOT NULL DEFAULT '' COMMENT '物料色号，空为通用',
    min_qty DECIMAL(20,8) UNSIGNED NOT NULL COMMENT '最小适用量，含边界',
    loss_rate DECIMAL(20,8) UNSIGNED NULL COMMENT '损耗率百分数',
    price DECIMAL(20,8) UNSIGNED NULL COMMENT '采购单价',
    valid_from DATE NOT NULL COMMENT '生效日',
    valid_to DATE NULL COMMENT '截止日，含当日',
    remark VARCHAR(300) NOT NULL DEFAULT '' COMMENT '说明',
    status VARCHAR(12) NOT NULL DEFAULT 'DRAFT' COMMENT '规则状态',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_pricing_active (material_id, unit_name, spec, color_code, min_qty, valid_from,
        ((IF(status='APPROVED', IFNULL(supplier_id,0), NULL))), ((IFNULL(currency_id,0)))),
    KEY idx_pricing_match (material_id, status, supplier_id, currency_id, valid_from),
    KEY idx_pricing_supplier (supplier_id),
    KEY idx_pricing_currency (currency_id),
    CONSTRAINT ck_pricing_status CHECK (status IN ('DRAFT', 'APPROVED', 'DISABLED')),
    CONSTRAINT ck_pricing_data CHECK (min_qty >= 0 AND unit_name <> '' AND (valid_to IS NULL OR valid_from <= valid_to)),
    CONSTRAINT ck_pricing_kind CHECK (
        (price IS NOT NULL AND price >= 0 AND supplier_id IS NOT NULL AND loss_rate IS NULL)
        OR (price IS NULL AND supplier_id IS NULL AND currency_id IS NULL AND loss_rate IS NOT NULL AND loss_rate >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理-阶梯损耗与供应商采购价';
-- status：DRAFT 草稿，APPROVED 已审，DISABLED 停用。
