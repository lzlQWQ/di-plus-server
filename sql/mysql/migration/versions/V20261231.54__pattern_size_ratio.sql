-- .53 已完整验收且版单尺码比_核对.sql 前置检查无异常后执行一次。仅建空表，DDL 隐式提交。
-- 不生成历史系数，不依据部位尺寸或最新版本改写款号分码单耗。业务引用由版单与款号锁内核验。
CREATE TABLE product_pattern_size_ratio (
    id bigint(20) unsigned NOT NULL COMMENT '系数行主键',
    pattern_id bigint(20) unsigned NOT NULL COMMENT '所属版单主键',
    item_size_id bigint(20) unsigned NOT NULL COMMENT '本款尺码主键',
    size_code varchar(64) NOT NULL COMMENT '本款尺码编码',
    size_name varchar(160) NOT NULL COMMENT '本款尺码名称',
    coefficient decimal(16,4) unsigned NOT NULL COMMENT '尺码系数',
    sort_order int unsigned NOT NULL COMMENT '尺码行序',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_pattern_ratio_size (pattern_id,item_size_id),
    KEY idx_pattern_ratio_reference (item_size_id,deleted,pattern_id),
    CONSTRAINT ck_pattern_ratio_order CHECK (sort_order > 0),
    CONSTRAINT ck_pattern_ratio_deleted CHECK (deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案 · 版单尺码系数';
