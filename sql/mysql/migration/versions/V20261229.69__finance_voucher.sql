-- 仅新增财务主单、分录，不修改既有单据或授权。存在同名表时中止并核对，禁止重放。
CREATE TABLE finance_voucher (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `kind` varchar(24) NOT NULL COMMENT '页面类型',
    `number` varchar(18) NOT NULL COMMENT '统一编号',
    `status` varchar(16) NOT NULL COMMENT '凭证或配置状态',
    `name` varchar(100) DEFAULT NULL COMMENT '账套或模板名称',
    `department_id` bigint(20) unsigned DEFAULT NULL COMMENT '凭证建档部门',
    `book_id` bigint(20) unsigned DEFAULT NULL COMMENT '账套',
    `source_type` varchar(32) DEFAULT NULL COMMENT '来源类型',
    `debit_id` bigint(20) unsigned DEFAULT NULL COMMENT '借方科目',
    `credit_id` bigint(20) unsigned DEFAULT NULL COMMENT '贷方科目',
    `template_id` bigint(20) unsigned DEFAULT NULL COMMENT '制证模板',
    `source_id` bigint(20) unsigned DEFAULT NULL COMMENT '原单',
    `source_version` int unsigned DEFAULT NULL COMMENT '制证时原单版本',
    `external_no` varchar(80) DEFAULT NULL COMMENT '外来凭证号',
    `date` date DEFAULT NULL COMMENT '记账日期',
    `amount` decimal(23,2) unsigned DEFAULT NULL COMMENT '本币合计',
    `remark` varchar(300) DEFAULT NULL COMMENT '备注或摘要',
    `attempts` int unsigned NOT NULL COMMENT '模拟上传次数',
    `failure` varchar(100) DEFAULT NULL COMMENT '模拟失败原因',
    `version` int unsigned NOT NULL COMMENT '乐观锁版本',
    `deleted` tinyint unsigned NOT NULL COMMENT '逻辑删除',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    live_marker tinyint unsigned GENERATED ALWAYS AS (IF(status <> 'VOID' AND deleted=0,1,NULL)) STORED COMMENT '有效来源占位',
    PRIMARY KEY (id),
    UNIQUE KEY uk_voucher_number (number),
    UNIQUE KEY uk_voucher_name (kind,name),
    UNIQUE KEY uk_voucher_external (book_id,external_no,live_marker),
    UNIQUE KEY uk_voucher_source (source_id,source_type,book_id,live_marker),
    KEY idx_voucher_page (kind,deleted,create_time,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务·财务账套、制证模板与凭证';

-- kind：book 账套、template 模板、voucher 凭证。
-- status：DISABLED 停用、ENABLED 启用、DRAFT 草稿、APPROVED 已审核、FAILED 模拟失败、UPLOADED 模拟已上传、VOID 作废。
-- source_type：payableopening 应付期初、payableadjust 应付调账、payableexpense 应付异常、payablestatement 应付对账、payout 付款、prepayment 预付、receivableopening 应收期初、receivableadjust 应收调账、receivablestatement 应收对账、receipt 收款、advance 预收、costshare 成本分摊。
-- deleted：0 正常、1 已删除。live_marker：1 有效、空 已释放。
CREATE TABLE finance_voucher_line (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `document_id` bigint(20) unsigned NOT NULL COMMENT '凭证',
    `seq` int unsigned NOT NULL COMMENT '分录行序',
    `subject_id` bigint(20) unsigned NOT NULL COMMENT '科目',
    `debit` decimal(23,2) unsigned NOT NULL COMMENT '借方金额',
    `credit` decimal(23,2) unsigned NOT NULL COMMENT '贷方金额',
    `memo` varchar(200) DEFAULT NULL COMMENT '分录摘要',
    `version` int unsigned NOT NULL COMMENT '乐观锁版本',
    `deleted` tinyint unsigned NOT NULL COMMENT '逻辑删除',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_voucher_line_doc (document_id,deleted,seq),
    KEY idx_voucher_line_subject (subject_id,deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务·记账凭证分录';

-- deleted：0 正常、1 已删除。
