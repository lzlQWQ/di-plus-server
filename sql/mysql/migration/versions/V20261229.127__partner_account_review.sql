-- 收款账户与财务复核。升级前备份两表。仅执行一次，旧单来源版本留空，保留原来的户名与账号审核范围。
-- 沿用 uk_account_change_pending，同一账户跨版本也仅允许一个待审单。旧账户不回刷，历史结算不更新。
ALTER TABLE partner_account
    ADD COLUMN `receiving_bank` varchar(160) DEFAULT NULL COMMENT '收款银行' AFTER swift_code,
    ADD COLUMN `invoice_type` varchar(16) DEFAULT NULL COMMENT '票种' AFTER `receiving_bank`,
    ADD COLUMN `invoice_tax_rate` decimal(7,4) unsigned DEFAULT NULL COMMENT '票面税率（%）' AFTER `invoice_type`,
    ADD COLUMN `actual_tax_rate` decimal(7,4) unsigned DEFAULT NULL COMMENT '实收税点（%）' AFTER `invoice_tax_rate`;

ALTER TABLE partner_account_change
    ADD COLUMN source_version int unsigned DEFAULT NULL COMMENT '申请时的账户版本' AFTER bank_account,
    ADD COLUMN before_bank_id bigint unsigned DEFAULT NULL COMMENT '原银行目录关联' AFTER source_version,
    ADD COLUMN `before_receiving_bank` varchar(160) DEFAULT NULL COMMENT '原收款银行' AFTER before_bank_id,
    ADD COLUMN `receiving_bank` varchar(160) DEFAULT NULL COMMENT '拟变更收款银行' AFTER `before_receiving_bank`,
    ADD COLUMN `before_bank_name` varchar(160) DEFAULT NULL COMMENT '原开户行' AFTER `receiving_bank`,
    ADD COLUMN `bank_name` varchar(160) DEFAULT NULL COMMENT '拟变更开户行' AFTER `before_bank_name`,
    ADD COLUMN `before_bank_code` varchar(50) DEFAULT NULL COMMENT '原银行代码' AFTER `bank_name`,
    ADD COLUMN `bank_code` varchar(50) DEFAULT NULL COMMENT '拟变更银行代码' AFTER `before_bank_code`,
    ADD COLUMN `before_bank_number` varchar(50) DEFAULT NULL COMMENT '原开户行行号' AFTER `bank_code`,
    ADD COLUMN `bank_number` varchar(50) DEFAULT NULL COMMENT '拟变更开户行行号' AFTER `before_bank_number`,
    ADD COLUMN `before_status` tinyint unsigned DEFAULT NULL COMMENT '原账户状态' AFTER `bank_number`,
    ADD COLUMN `status` tinyint unsigned DEFAULT NULL COMMENT '拟变更账户状态' AFTER `before_status`,
    ADD COLUMN `before_account_type` tinyint unsigned DEFAULT NULL COMMENT '原账户性质' AFTER `status`,
    ADD COLUMN `account_type` tinyint unsigned DEFAULT NULL COMMENT '拟变更账户性质' AFTER `before_account_type`,
    ADD COLUMN `before_swift_code` varchar(50) DEFAULT NULL COMMENT '原国际交易代码' AFTER `account_type`,
    ADD COLUMN `swift_code` varchar(50) DEFAULT NULL COMMENT '拟变更国际交易代码' AFTER `before_swift_code`,
    ADD COLUMN `before_taxpayer_number` varchar(100) DEFAULT NULL COMMENT '原纳税人识别号' AFTER `swift_code`,
    ADD COLUMN `taxpayer_number` varchar(100) DEFAULT NULL COMMENT '拟变更纳税人识别号' AFTER `before_taxpayer_number`,
    ADD COLUMN `before_address` varchar(255) DEFAULT NULL COMMENT '原开票地址' AFTER `taxpayer_number`,
    ADD COLUMN `address` varchar(255) DEFAULT NULL COMMENT '拟变更开票地址' AFTER `before_address`,
    ADD COLUMN `before_phone` varchar(64) DEFAULT NULL COMMENT '原开票电话' AFTER `address`,
    ADD COLUMN `phone` varchar(64) DEFAULT NULL COMMENT '拟变更开票电话' AFTER `before_phone`,
    ADD COLUMN `before_invoice_type` varchar(16) DEFAULT NULL COMMENT '原票种' AFTER `phone`,
    ADD COLUMN `invoice_type` varchar(16) DEFAULT NULL COMMENT '拟变更票种' AFTER `before_invoice_type`,
    ADD COLUMN `before_invoice_tax_rate` decimal(7,4) unsigned DEFAULT NULL COMMENT '原票面税率（%）' AFTER `invoice_type`,
    ADD COLUMN `invoice_tax_rate` decimal(7,4) unsigned DEFAULT NULL COMMENT '拟变更票面税率（%）' AFTER `before_invoice_tax_rate`,
    ADD COLUMN `before_actual_tax_rate` decimal(7,4) unsigned DEFAULT NULL COMMENT '原实收税点（%）' AFTER `invoice_tax_rate`,
    ADD COLUMN `actual_tax_rate` decimal(7,4) unsigned DEFAULT NULL COMMENT '拟变更实收税点（%）' AFTER `before_actual_tax_rate`;

-- 两表票种为 SPECIAL 专票、NORMAL 普票、NONE 无，NULL 表示尚未登记。
-- status 及 before_status 为 0 停用、1 启用。account_type 及 before_account_type 为 1 私账、2 公账。
