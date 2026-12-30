-- 依赖 V20261229.69。停写凭证并核对有效外来凭证均有账套，账套内外来号无重复，新表尚不存在。
-- 记账凭证拥有占用行。换账套后继续保留原占用，换回时复用，整张作废后释放所有账套。
CREATE TABLE finance_voucher_external_claim (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    document_id bigint(20) unsigned NOT NULL COMMENT '记账凭证',
    book_id bigint(20) unsigned NOT NULL COMMENT '占用账套',
    external_no varchar(80) NOT NULL COMMENT '外来凭证号',
    released tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否已作废释放',
    live_marker tinyint unsigned GENERATED ALWAYS AS (IF(released=0,1,NULL)) STORED COMMENT '有效来源占位',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_voucher_external_owner (book_id,external_no,live_marker),
    UNIQUE KEY uk_voucher_external_doc (document_id,book_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务·外来记账凭证账套占用';
-- released：0 占用、1 已释放。live_marker：1 占用、空 已释放。

-- 旧版外来凭证不可换账套，每张有效凭证只有一笔占用，沿用该凭证主键。新增行由应用生成主键。
-- 回填不忽略冲突。建表隐式提交，若回填失败，保持停写并核查来源和表状态，禁止重放建表。
INSERT INTO finance_voucher_external_claim
    (id,document_id,book_id,external_no,create_by,create_time,update_by,update_time)
SELECT v.id,v.id,v.book_id,v.external_no,v.create_by,v.create_time,v.update_by,v.update_time
FROM finance_voucher v
WHERE v.kind='voucher' AND v.deleted=0 AND v.status<>'VOID' AND v.external_no IS NOT NULL;
