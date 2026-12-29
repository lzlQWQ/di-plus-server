-- 依赖 V20261229.69。停写后确认表和列均未创建；历史单据沿用原主表来源，不回填或重放。
ALTER TABLE finance_voucher
    ADD COLUMN adjustment_id bigint(20) unsigned DEFAULT NULL COMMENT '应付对账模板调价差额科目' AFTER credit_id;

-- 每个来源在一张凭证内仅出现一次。同一账套的有效来源不可重复使用，作废时释放，保留历史。
CREATE TABLE finance_voucher_source (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    document_id bigint(20) unsigned NOT NULL COMMENT '记账凭证',
    book_id bigint(20) unsigned NOT NULL COMMENT '财务账套',
    source_type varchar(32) NOT NULL COMMENT '原单类型',
    source_id bigint(20) unsigned NOT NULL COMMENT '原单',
    source_version int unsigned NOT NULL COMMENT '制证时原单版本',
    amount decimal(23,2) NOT NULL COMMENT '带方向的原单本币金额',
    original_amount decimal(23,2) DEFAULT NULL COMMENT '调价拆分时带方向的调价前本币金额',
    released tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否已作废释放',
    live_marker tinyint unsigned GENERATED ALWAYS AS (IF(released=0,1,NULL)) STORED COMMENT '有效来源占位',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_voucher_source_owner (source_id,source_type,book_id,live_marker),
    UNIQUE KEY uk_voucher_source_doc (document_id,source_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务·记账凭证原单关联与占用';
-- source_type：payableopening 应付期初、payableadjust 应付调账、payableexpense 应付异常、payablestatement 应付对账、payout 付款、prepayment 预付、receivableopening 应收期初、receivableadjust 应收调账、receivableexpense 应收异常、receivablestatement 应收对账、receipt 收款、advance 预收、costshare 成本分摊。
-- released：0 占用、1 已释放；live_marker：1 占用、空 已释放。负调账和退货可使两项金额为负。
