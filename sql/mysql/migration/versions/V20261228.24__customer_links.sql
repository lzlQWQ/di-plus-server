-- 客户主营分类与收货地址。执行前备份 customer_archive 并确认新列与新表不存在。
-- 回退先导出地址和分类，再切回旧版本并按备份恢复。保留原 delivery_address，不填充、不覆盖。
ALTER TABLE `customer_archive`
    ADD COLUMN `main_categories` json DEFAULT NULL COMMENT '主营分类' AFTER `factory_certification_require`;

CREATE TABLE `customer_address` (
    `id` bigint(20) unsigned NOT NULL COMMENT '收货地址主键',
    `customer_id` bigint(20) unsigned NOT NULL COMMENT '客户主键',
    `address` varchar(500) NOT NULL COMMENT '收货地址',
    `preferred` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '默认收货地址',
    `sort_order` int unsigned NOT NULL COMMENT '排序号',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY idx_customer_address_parent (customer_id,deleted,sort_order,id),
    CONSTRAINT chk_customer_address_value CHECK (preferred IN (0,1) AND CHAR_LENGTH(TRIM(address)) > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='客户档案·收货地址明细';
-- preferred：0 否，1 是。deleted：0 正常，1 已删除。
