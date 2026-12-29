-- 停写并备份后单次执行。失败时复核对象和备份，结构异常先按备份恢复，禁止整批重跑。
-- B08 公司共用参数。仅创建方案和启用历史两表，不触碰客户、供应商、货箱和历史订单。
-- 部署前检查同名对象。若已存在先逐列比对，已有表时停止，结构一致则跳过本文件。回退先停入口并保留历史数据。
CREATE TABLE sales_packaging (
    id bigint(20) unsigned NOT NULL COMMENT '方案主键',
    code varchar(18) NOT NULL COMMENT '方案统一编号',
    `name` varchar(100) NOT NULL COMMENT '方案名称',
    `customer_id` bigint(20) unsigned DEFAULT NULL COMMENT '客户',
    `supplier_id` bigint(20) unsigned DEFAULT NULL COMMENT '箱材供应商',
    `pack_method` tinyint unsigned NOT NULL COMMENT '包装方式',
    `qty_start` decimal(18,4) unsigned NOT NULL COMMENT '起始件数',
    `qty_end` decimal(18,4) unsigned NOT NULL COMMENT '截止件数',
    `low_limit` decimal(7,4) unsigned NOT NULL COMMENT '短装率百分比',
    `up_limit` decimal(7,4) unsigned NOT NULL COMMENT '溢装率百分比',
    `capacity` int unsigned NOT NULL COMMENT '每箱件数',
    `box_type` tinyint unsigned NOT NULL COMMENT '包材类型',
    `unit` varchar(2) NOT NULL COMMENT '箱规单位',
    `length` decimal(14,4) unsigned NOT NULL COMMENT '箱长',
    `width` decimal(14,4) unsigned NOT NULL COMMENT '箱宽',
    `height` decimal(14,4) unsigned NOT NULL COMMENT '箱高',
    `base_price` decimal(18,6) unsigned NOT NULL COMMENT '基准单价',
    `formula` varchar(255) NOT NULL COMMENT '箱价公式',
    `remark` varchar(500) DEFAULT NULL COMMENT '包装说明',
    parts json NOT NULL COMMENT '包装物及单箱用量和成本依据',
    disabled_flag tinyint unsigned NOT NULL DEFAULT 1 COMMENT '停用',
    active_name varchar(125) GENERATED ALWAYS AS (IF(deleted = 0, CONCAT(COALESCE(customer_id, 0), '-', name), NULL)) STORED COMMENT '同一客户有效名称防重复',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '并发版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sales_packaging_code (code),
    UNIQUE KEY uk_sales_packaging_name (active_name),
    KEY idx_sales_packaging_match (customer_id, disabled_flag, deleted, qty_start, qty_end),
    KEY idx_sales_packaging_list (deleted, create_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='销售管理·客户包装方案与短溢计价';
-- pack_method 1混款混色 2混款混码 3混款混色混码 4单色单码 5混色混码
-- box_type 1纸箱 2天地板，unit cm公分 in英寸 mm毫米，disabled_flag 与 deleted 1为是 0为否
-- 启用成功追加历史，一个方案的同一版本最多留一条。失败时保留已成功的表，逐表核对后只执行缺失建表。
CREATE TABLE sales_packaging_history (
    id bigint(20) unsigned NOT NULL COMMENT '启用历史主键',
    packaging_id bigint(20) unsigned NOT NULL COMMENT '所属包装方案',
    scheme_version int unsigned NOT NULL COMMENT '启用完成时方案版本',
    content json NOT NULL COMMENT '启用时的箱规和包装物计价依据',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sales_packaging_history_version (packaging_id, scheme_version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='销售管理·包装方案启用历史';
