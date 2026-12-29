-- 依赖原款号主表及 V20261229.33。旧款沿用正式款、未审、未送报价。
CREATE TABLE product_application (
    id BIGINT UNSIGNED NOT NULL COMMENT '申请主键',
    department_id BIGINT UNSIGNED NOT NULL COMMENT '申请部门',
    number VARCHAR(18) NOT NULL COMMENT '申请单号',
    name VARCHAR(160) NOT NULL COMMENT '货品名称',
    design_description VARCHAR(1000) NOT NULL COMMENT '款式说明',
    unit_id BIGINT UNSIGNED NOT NULL COMMENT '计量单位字典项',
    estimate_qty INT UNSIGNED NOT NULL COMMENT '预计数量',
    withdrawn_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否撤回',
    item_id BIGINT UNSIGNED NULL COMMENT '已生成款号主键',
    version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '删除标记',
    create_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_application_number (number),
    UNIQUE KEY uk_application_item (item_id),
    KEY idx_application_creator (create_by, deleted, create_time),
    KEY idx_application_department (department_id, deleted, create_time),
    CONSTRAINT ck_application_flow CHECK (estimate_qty > 0 AND withdrawn_flag IN (0,1) AND (item_id IS NULL OR withdrawn_flag=0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理：款号申请及转款追溯';
-- withdrawn_flag 0 未撤回，1 已撤回。item_id 非空表示已转款。
ALTER TABLE product_item
    ADD COLUMN design_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否设计款' AFTER parts_approved_flag,
    ADD COLUMN approved_flag TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '款号审核标记' AFTER design_flag,
    ADD COLUMN quote_customer_id BIGINT UNSIGNED NULL COMMENT '送审报价客户' AFTER approved_flag,
    ADD CONSTRAINT ck_product_item_flow CHECK (design_flag IN (0,1) AND approved_flag IN (0,1));
-- design_flag 0 正式款，1 设计款。approved_flag 0 未审，1 已审。
