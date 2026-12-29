-- 依赖 V20261228.45 及 V20261229.70。升级前备份，停写后核验旧 CHECK、列和表。
-- 仅执行一次，无历史回填。若已创建部分对象，按迁移前备份恢复后再执行。
-- 只保留一个生效的销售预收来源占用，作废、冲销后释放，历史引用保留。
ALTER TABLE finance_document
    ADD COLUMN advance_sales_id bigint unsigned DEFAULT NULL COMMENT '来源销售单' AFTER settled,
    ADD COLUMN contract_no varchar(80) DEFAULT NULL COMMENT '客户合同号' AFTER advance_sales_id,
    ADD CONSTRAINT chk_finance_advance_source CHECK (
        (advance_sales_id IS NULL AND contract_no IS NULL) OR
        (kind='advance' AND advance_sales_id IS NOT NULL AND advance_sales_id>0 AND contract_no IS NOT NULL AND CHAR_LENGTH(TRIM(contract_no))>0)
    );

ALTER TABLE finance_line
    DROP CHECK chk_finance_origin_v45,
    ADD CONSTRAINT chk_finance_origin_v71 CHECK (
        (source_type IS NULL AND source_id IS NULL) OR
        (source_type IS NOT NULL AND source_id IS NOT NULL AND source_id > 0 AND source_type IN (
            'SALE','SALE_RETURN','SUPPLY','COOP','receivablestatement','receivableopening',
            'receivableadjust','payablestatement','payableopening','payableadjust',
            'FABRIC_PURCHASE','ACCESSORY_PURCHASE','BUY','PROCESS','MATERIAL','payableexpense','receivableexpense'
        ))
    );

-- 已审销售单实时进入待预收池。没有状态行代表从未关单，恢复保留版本，不覆盖来源单。
CREATE TABLE finance_advance_pool (
    sales_id bigint unsigned NOT NULL COMMENT '销售单主键',
    document_id bigint unsigned DEFAULT NULL COMMENT '当前占用预收单',
    closed tinyint unsigned NOT NULL COMMENT '关闭标记',
    version int unsigned NOT NULL COMMENT '乐观锁版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (sales_id),
    UNIQUE KEY uk_finance_advance_claim (document_id),
    CONSTRAINT chk_finance_pool_available CHECK (closed=0 OR document_id IS NULL),
    CONSTRAINT chk_finance_pool_closed CHECK (closed IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务往来·销售待预收来源关单';
-- closed 0 已恢复、1 已关闭。记录范围继承销售订单。
