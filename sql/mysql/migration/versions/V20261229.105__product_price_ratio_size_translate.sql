-- 当前公司共享的产品档案参数。仅在目标 DI+ 实例按版本执行一次。
CREATE TABLE product_price_ratio (
    id BIGINT UNSIGNED NOT NULL COMMENT '参数主键',
    code VARCHAR(32) NOT NULL COMMENT '系数编码',
    link VARCHAR(20) NULL COMMENT '环节',
    notice_type VARCHAR(50) NULL COMMENT '通知类型',
    order_type VARCHAR(50) NULL COMMENT '订单类型',
    dispatch_type VARCHAR(50) NOT NULL COMMENT '派工类型',
    warehouse_id BIGINT UNSIGNED NOT NULL COMMENT '适用车间仓库',
    category_id BIGINT UNSIGNED NOT NULL COMMENT '款号分类',
    multiple DECIMAL(16,4) UNSIGNED NOT NULL COMMENT '价格系数',
    min_qty DECIMAL(16,6) UNSIGNED NOT NULL COMMENT '数量下限（不含）',
    max_qty DECIMAL(16,6) UNSIGNED NOT NULL COMMENT '数量上限（含）',
    effective_date DATE NOT NULL COMMENT '生效日期',
    special_type TINYINT UNSIGNED NOT NULL COMMENT '特殊类型',
    state TINYINT UNSIGNED NOT NULL COMMENT '状态',
    auto_code TINYINT UNSIGNED NOT NULL COMMENT '系统发号',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_live_code (code,(IF(deleted=0,1,NULL))),
    KEY idx_matching (warehouse_id,category_id,dispatch_type,deleted,min_qty,max_qty),
    KEY idx_created (deleted,create_time,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案·价格系数';
-- state 0 待启用、1 启用、2 停用。special_type 0 普通、1 时间、2 品类、3 零价。

CREATE TABLE product_size_translate (
    id BIGINT UNSIGNED NOT NULL COMMENT '参数主键',
    size_code VARCHAR(50) NOT NULL COMMENT '尺码编码',
    translation VARCHAR(50) NOT NULL COMMENT '译文',
    add_number TINYINT UNSIGNED NOT NULL COMMENT '保留数字',
    add_clothing_notes TINYINT UNSIGNED NOT NULL COMMENT '加服饰备注',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_live_code (size_code,(IF(deleted=0,1,NULL))),
    KEY idx_created (deleted,create_time,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案·码制翻译';
