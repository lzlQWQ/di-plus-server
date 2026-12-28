-- 客户授权价及等级价。仅在新表不存在时执行，执行前备份。回退须先导出新价格记录再按备份恢复。
-- 旧规格出货价不迁移。客户与价格类型二选一，审核时按同一规格和目标锁定校验生效期。
CREATE TABLE `product_customer_price` (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `sku_id` bigint(20) unsigned NOT NULL COMMENT '货品规格',
    `customer_id` bigint(20) unsigned DEFAULT NULL COMMENT '授权客户',
    `price_type` varchar(64) DEFAULT NULL COMMENT '客户价格类型字典值',
    `price` decimal(18,4) unsigned NOT NULL COMMENT '销售单价（元）',
    `effective_from` date DEFAULT NULL COMMENT '生效日期（含）',
    `effective_to` date DEFAULT NULL COMMENT '截止日期（含）',
    `remark` varchar(500) DEFAULT NULL COMMENT '备注',
    `approved_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '价格审核状态',
    `approver_id` bigint(20) unsigned DEFAULT NULL COMMENT '审核人',
    `approve_time` datetime DEFAULT NULL COMMENT '审核时间',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY idx_customer_price_sku (sku_id,deleted,approved_flag,customer_id,price_type),
    KEY idx_customer_price_target (customer_id,deleted,create_time,id),
    KEY idx_customer_price_type (price_type,deleted,create_time,id),
    CONSTRAINT chk_customer_price_target CHECK ((customer_id IS NULL) <> (price_type IS NULL) AND (customer_id IS NULL OR customer_id > 0) AND (price_type IS NULL OR CHAR_LENGTH(TRIM(price_type)) > 0)),
    CONSTRAINT chk_customer_price_approval CHECK ((approved_flag=0 AND approver_id IS NULL AND approve_time IS NULL) OR (approved_flag=1 AND approver_id IS NOT NULL AND approve_time IS NOT NULL)),
    CONSTRAINT chk_customer_price_value CHECK (price >= 0 AND (effective_to IS NULL OR effective_from IS NULL OR effective_to >= effective_from))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='价格管理·客户授权价与等级价';
-- approved_flag：0 未审核，1 已审核。deleted：0 正常，1 删除。
