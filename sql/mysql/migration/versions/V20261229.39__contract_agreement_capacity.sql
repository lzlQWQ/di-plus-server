-- 基础档案与订单 .39。先核对目标库、四张主表、引用表及两个可选采购列，DDL 分段提交，中断按列检查。

CREATE TABLE basic_contract_party (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `number` varchar(48) NOT NULL COMMENT '编号',
    `company_id` bigint(20) unsigned NOT NULL COMMENT '所属公司',
    `name` varchar(160) NOT NULL COMMENT '名称',
    `short_name` varchar(80) NULL COMMENT '简称',
    `name_en` varchar(180) NULL COMMENT '英文名称',
    `name_tw` varchar(180) NULL COMMENT '繁体名称',
    `name_vi` varchar(180) NULL COMMENT '越南语名称',
    `name_ja` varchar(180) NULL COMMENT '日文名称',
    `legal_representative` varchar(80) NULL COMMENT '法定代表人',
    `company_address` varchar(240) NULL COMMENT '公司地址',
    `link_name` varchar(80) NULL COMMENT '联系人',
    `link_tel` varchar(50) NULL COMMENT '联系电话',
    `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用',
    `shared_ids` json NULL COMMENT '共享公司',
    `remark` varchar(500) NULL COMMENT '备注',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '已删除',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_basic_contract_party_number (number),
    UNIQUE KEY uk_basic_contract_party_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案·合同主体';
-- deleted 1 已删除。disabled_flag 1 已停用。approved 1 已审核。

CREATE TABLE basic_contract_title (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `number` varchar(48) NOT NULL COMMENT '编号',
    `party_id` bigint(20) unsigned NOT NULL COMMENT '合同主体',
    `name` varchar(160) NOT NULL COMMENT '名称',
    `short_name` varchar(80) NULL COMMENT '简称',
    `name_en` varchar(180) NULL COMMENT '英文名称',
    `name_tw` varchar(180) NULL COMMENT '繁体名称',
    `name_vi` varchar(180) NULL COMMENT '越南语名称',
    `name_ja` varchar(180) NULL COMMENT '日文名称',
    `legal_representative` varchar(80) NULL COMMENT '法定代表人',
    `company_address` varchar(240) NULL COMMENT '公司地址',
    `link_name` varchar(80) NULL COMMENT '联系人',
    `link_tel` varchar(50) NULL COMMENT '联系电话',
    `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用',
    `tax_no` varchar(64) NULL COMMENT '税号',
    `bank_name` varchar(160) NULL COMMENT '开户银行',
    `bank_account` varchar(80) NULL COMMENT '银行账号',
    `remark` varchar(500) NULL COMMENT '备注',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '已删除',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_basic_contract_title_number (number),
    UNIQUE KEY uk_basic_contract_title_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案·合同抬头';
-- deleted 1 已删除。disabled_flag 1 已停用。approved 1 已审核。

CREATE TABLE basic_agreement (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `number` varchar(48) NOT NULL COMMENT '编号',
    `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门',
    `name` varchar(160) NOT NULL COMMENT '协议名称',
    `party_id` bigint(20) unsigned NOT NULL COMMENT '合同主体',
    `supplier_id` bigint(20) unsigned NULL COMMENT '供应商',
    `factory_id` bigint(20) unsigned NULL COMMENT '加工厂',
    `begin_date` date NOT NULL COMMENT '生效日期',
    `end_date` date NOT NULL COMMENT '截止日期',
    `terms` varchar(4000) NOT NULL COMMENT '协议条款',
    `approved` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '已审核',
    `remark` varchar(500) NULL COMMENT '备注',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '已删除',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_basic_agreement_number (number),
    KEY idx_agreement_factory (factory_id, approved, end_date),
    KEY idx_agreement_supplier (supplier_id, approved, end_date),
    KEY idx_agreement_party (party_id, approved),
    KEY idx_department (department_id, create_by)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案·往来框架协议';
-- deleted 1 已删除。disabled_flag 1 已停用。approved 1 已审核。

CREATE TABLE basic_capacity (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `number` varchar(48) NOT NULL COMMENT '编号',
    `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门',
    `factory_id` bigint(20) unsigned NOT NULL COMMENT '加工厂',
    `line_id` bigint(20) unsigned NOT NULL COMMENT '生产线',
    `period_start` date NOT NULL COMMENT '计划月份',
    `people_qty` int unsigned NOT NULL COMMENT '车工人数',
    `hours` decimal(12,4) unsigned NOT NULL COMMENT '日工时',
    `days` decimal(12,4) unsigned NOT NULL COMMENT '工作天数',
    `attendance` decimal(12,4) unsigned NOT NULL COMMENT '出勤率（%）',
    `efficiency` decimal(12,4) unsigned NOT NULL COMMENT '效率（%）',
    `smv` decimal(12,4) unsigned NOT NULL COMMENT '单件标准分钟',
    `capacity_qty` decimal(24,0) unsigned NOT NULL COMMENT '计划件数',
    `remark` varchar(500) NULL COMMENT '备注',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '已删除',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_basic_capacity_number (number),
    UNIQUE KEY uk_capacity_period (factory_id, line_id, period_start),
    KEY idx_department (department_id, create_by)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案·工厂产能计划';
-- deleted 1 已删除。disabled_flag 1 已停用。approved 1 已审核。

CREATE TABLE basic_agreement_usage (
    id bigint(20) unsigned NOT NULL COMMENT '受控原单主键',
    source_type varchar(48) NOT NULL COMMENT '来源单据资源',
    agreement_id bigint(20) unsigned NOT NULL COMMENT '审核依据协议',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id, source_type),
    KEY idx_agreement_usage (agreement_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案·发单协议有效引用';

-- 老订单不推断抬头，保留空值。升级中断时先核实本段是否已成功。
ALTER TABLE trade_order
    ADD COLUMN contract_title_id bigint(20) unsigned DEFAULT NULL COMMENT '采购合同抬头主键' AFTER bank_account_id,
    ADD COLUMN contract_title_name varchar(160) DEFAULT NULL COMMENT '采购合同抬头名称' AFTER bank_account_name;
