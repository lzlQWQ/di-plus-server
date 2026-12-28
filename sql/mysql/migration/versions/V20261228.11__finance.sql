-- 财务往来。仅适用于三张新表均不存在的库。停止写入并备份后执行，DDL 中断按备份恢复。
-- 期初和调账允许正负数，入账及冲销按方向保存带符号金额。预收款减少应收，不接入资金通道。

CREATE TABLE `finance_document` (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `number` varchar(18) NOT NULL COMMENT '单号',
    `kind` varchar(32) NOT NULL COMMENT '单据类别',
    `status` varchar(16) NOT NULL COMMENT '状态',
    `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门',
    `biz_date` date NOT NULL COMMENT '业务日期',
    `partner_type` varchar(16) NOT NULL COMMENT '往来类型',
    `partner_id` bigint(20) unsigned NOT NULL COMMENT '往来单位',
    `currency_id` bigint(20) unsigned NOT NULL COMMENT '币种',
    `currency_code` varchar(48) NOT NULL COMMENT '同一币种跨期间归集编码',
    `exchange_rate` decimal(12,6) unsigned NOT NULL COMMENT '汇率',
    `account_id` bigint(20) unsigned DEFAULT NULL COMMENT '收款账户',
    `receipt_no` varchar(80) DEFAULT NULL COMMENT '收款参考号',
    `remark` varchar(500) DEFAULT NULL COMMENT '备注',
    `total_amount` decimal(17,2) NOT NULL COMMENT '原币合计',
    `base_amount` decimal(23,2) NOT NULL COMMENT '本币合计',
    `approve_time` datetime DEFAULT NULL COMMENT '审核时间',
    `post_time` datetime DEFAULT NULL COMMENT '过账时间',
    `reverse_time` datetime DEFAULT NULL COMMENT '冲销时间',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    `opening_marker` tinyint unsigned GENERATED ALWAYS AS (CASE WHEN `kind` IN ('payableopening','receivableopening') AND `status`='POSTED' AND `deleted`=0 THEN 1 ELSE NULL END) STORED COMMENT '有效期初占位',
    `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_finance_number (`number`),
    UNIQUE KEY uk_finance_opening (kind,partner_type,partner_id,currency_code,opening_marker),
    KEY idx_finance_department (kind,deleted,department_id,create_time,id),
    KEY idx_finance_creator (kind,deleted,create_by,create_time,id),
    KEY idx_finance_currency (currency_id,deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务往来·应收应付单据';
-- kind：payableopening 应付款期初、payableadjust 应付调账单、payableexpense 应付异常费用单、receivableopening 应收款期初、advance 预收款单、receivableadjust 应收调账单。
-- status：DRAFT 草稿、APPROVED 已审核、POSTED 已过账、REVERSED 已冲销、VOID 已作废。
-- partner_type：SUPPLIER 供应商、FACTORY 加工厂、CUSTOMER 客户。deleted：0 正常、1 删除。

CREATE TABLE `finance_line` (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `document_id` bigint(20) unsigned NOT NULL COMMENT '所属财务单据',
    `seq` int unsigned NOT NULL COMMENT '单据内显示顺序',
    `subject_id` bigint(20) unsigned NOT NULL COMMENT '凭证科目',
    `amount` decimal(14,2) NOT NULL COMMENT '原币金额',
    `reason` varchar(500) DEFAULT NULL COMMENT '原因',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
    `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY idx_finance_lines (document_id,deleted,seq),
    KEY idx_finance_subject (subject_id,deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务往来·单据科目明细';
-- deleted：0 正常、1 删除。

CREATE TABLE `finance_entry` (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `document_id` bigint(20) unsigned NOT NULL COMMENT '所属财务单据',
    `event_type` varchar(16) NOT NULL COMMENT '入账事件',
    `amount` decimal(17,2) NOT NULL COMMENT '带方向的原币变动额',
    `base_amount` decimal(23,2) NOT NULL COMMENT '带方向的本币变动额',
    `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_finance_entry (document_id,event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务往来·过账冲销流水';
-- event_type：POSTED 过账、REVERSED 冲销。流水不可修改或删除。
