-- 仅新表不存在时执行，升级前停止写入并备份。单条 DDL 失败先核实结构，禁止覆盖已有数据。
-- 依赖财务、采购入库、销售出库及进出口费用档案。公司库隔离。没有默认人员授权。
CREATE TABLE `finance_trade_fee` (
    `id` bigint unsigned NOT NULL COMMENT '单据主键',
    `number` varchar(24) NOT NULL COMMENT '进出口财务单号',
    `kind` varchar(16) NOT NULL COMMENT '出口发票、进口费用或费用申请',
    `status` varchar(16) NOT NULL COMMENT '草稿、已提交、已审核、已财审、已确认、已退回或已作废',
    `department_id` bigint unsigned NOT NULL COMMENT '建档部门',
    `source_id` bigint unsigned DEFAULT NULL COMMENT '销售出库或采购入库单主键',
    `source_line_id` bigint unsigned DEFAULT NULL COMMENT '销售出库货品行',
    `source_version` int unsigned DEFAULT NULL COMMENT '来源版本',
    `claim_key` varchar(80) DEFAULT NULL COMMENT '有效货品行或入库费用项目占用，作废置空',
    `quantity` decimal(20,6) unsigned DEFAULT NULL COMMENT '来源数量',
    `price` decimal(20,6) unsigned DEFAULT NULL COMMENT '销售出库单价',
    `declare_price` decimal(20,6) unsigned DEFAULT NULL COMMENT '申报价',
    `amount` decimal(22,2) unsigned DEFAULT NULL COMMENT '申报金额',
    `verified` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否已核价',
    `fee_id` bigint unsigned DEFAULT NULL COMMENT '进出口费用项目',
    `fee_amount` decimal(14,2) unsigned DEFAULT NULL COMMENT '申请或转异常费用金额',
    `expense_id` bigint unsigned DEFAULT NULL COMMENT '异常费用单主键',
    `voucher` varchar(100) DEFAULT NULL COMMENT '凭证编号',
    `remark` varchar(500) DEFAULT NULL COMMENT '申请事由或说明',
    `reason` varchar(300) DEFAULT NULL COMMENT '退回原因',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '修改人',
    `update_time` datetime DEFAULT NULL COMMENT '修改时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_trade_fee_number (number),
    UNIQUE KEY uk_trade_fee_claim (claim_key),
    KEY idx_trade_fee_source (kind,source_id,deleted,claim_key),
    KEY idx_trade_fee_department (department_id,deleted,create_time,id),
    KEY idx_trade_fee_creator (create_by,deleted,create_time,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务管理·进出口发票与费用申请';
-- kind：出口发票、进口费用、费用申请。status：草稿、已提交、已审核、已财审、已确认、已退回、已作废。
-- verified：0 未核价、1 已核价。deleted：0 正常、1 删除。来源 stock_document、stock_line、supply_record、basic_trade，目标 finance_document。
