-- 依赖 V20261229.27。仅在价格历史表尚不存在时执行，先备份库。无回填、无预授权。
-- 验收核对两组唯一键、来源互斥、空表和旧价未变。中断后检查表定义，不直接重放。
-- 回退先停写并另存已发生的历史记录，再按备份及对应程序版本恢复。
CREATE TABLE product_price_history (
    id bigint(20) unsigned NOT NULL COMMENT '历史记录主键',
    sku_id bigint(20) unsigned DEFAULT NULL COMMENT '原规格价格所属货品规格',
    customer_price_id bigint(20) unsigned DEFAULT NULL COMMENT '原客户或等级价格记录',
    source_version int unsigned NOT NULL COMMENT '变更前记录版本',
    po varchar(100) DEFAULT NULL COMMENT '原客户价限定的销售明细 PO',
    price decimal(18,4) unsigned DEFAULT NULL COMMENT '原客户或等级单价（元）',
    tag_price decimal(18,4) unsigned DEFAULT NULL COMMENT '原吊牌价（元）',
    out_price decimal(18,4) unsigned DEFAULT NULL COMMENT '原出货价（元）',
    cost_price decimal(18,4) unsigned DEFAULT NULL COMMENT '原成本价（元）',
    effective_from date DEFAULT NULL COMMENT '原生效日期',
    effective_to date DEFAULT NULL COMMENT '原失效日期（含）',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_price_history_sku (sku_id, source_version),
    UNIQUE KEY uk_price_history_customer (customer_price_id, source_version),
    CONSTRAINT chk_price_history_source CHECK (
        (sku_id IS NOT NULL AND customer_price_id IS NULL AND price IS NULL AND po IS NULL
            AND (tag_price IS NOT NULL OR out_price IS NOT NULL OR cost_price IS NOT NULL))
        OR (sku_id IS NULL AND customer_price_id IS NOT NULL AND price IS NOT NULL
            AND tag_price IS NULL AND out_price IS NULL AND cost_price IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品管理·改价前价格历史';
