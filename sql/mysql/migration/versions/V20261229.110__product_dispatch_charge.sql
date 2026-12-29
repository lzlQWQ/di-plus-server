-- 物流派工草稿计价关联，仅按版本建表，不回填旧单。
CREATE TABLE product_dispatch_charge (
    id BIGINT UNSIGNED NOT NULL COMMENT '计价主键',
    dispatch_id BIGINT UNSIGNED NOT NULL COMMENT '物流派工单',
    ratio_id BIGINT UNSIGNED NOT NULL COMMENT '使用的价格系数',
    sku_id BIGINT UNSIGNED NOT NULL COMMENT '计价来源规格',
    sku_version INT UNSIGNED NOT NULL COMMENT '来源规格版本',
    quantity DECIMAL(16,6) UNSIGNED NOT NULL COMMENT '计价数量',
    base_price DECIMAL(18,4) UNSIGNED NOT NULL COMMENT '计价出货价',
    multiple DECIMAL(16,4) UNSIGNED NOT NULL COMMENT '价格系数',
    adjust_price DECIMAL(35,8) UNSIGNED NOT NULL COMMENT '调整单价',
    amount DECIMAL(51,14) UNSIGNED NOT NULL COMMENT '计价金额',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '撤销标记',
    create_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_dispatch_charge (dispatch_id,(IF(deleted=0,1,NULL))),
    KEY idx_ratio (ratio_id,deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案·物流派工计价关联';
