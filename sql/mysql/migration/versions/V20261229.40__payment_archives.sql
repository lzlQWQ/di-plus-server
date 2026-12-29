-- 依赖往来单位主档及收款账户。仅创建三张独立表，不更新原单或既有权限。单次执行，重复执行在首个已有表停止。

CREATE TABLE basic_purpose (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `code` varchar(64) NOT NULL COMMENT '编码',
    `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '自动编码',
    `name` varchar(120) NOT NULL COMMENT '名称',
    `purpose_type` int unsigned NOT NULL COMMENT '用途类型',
    `business_type` varchar(100) DEFAULT NULL COMMENT '业务类型',
    `include_current` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '含本期',
    `enabled` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '启用',
    `system_preset` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '系统预置',
    `remark` varchar(500) DEFAULT NULL COMMENT '备注',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_basic_purpose_code (code),
    CONSTRAINT chk_purpose_type CHECK (purpose_type IN (1, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案·结算用途';

-- purpose_type 为 1 表示收款用途，2 表示付款用途。

CREATE TABLE basic_pay_method (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `code` varchar(64) NOT NULL COMMENT '编码',
    `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '自动编码',
    `name` varchar(120) NOT NULL COMMENT '名称',
    `category` tinyint unsigned NOT NULL COMMENT '分类节点',
    `parent_id` bigint(20) unsigned DEFAULT NULL COMMENT '上级分类',
    `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
    `nc_code` varchar(64) DEFAULT NULL COMMENT 'NC 编码',
    `nc_name` varchar(120) DEFAULT NULL COMMENT 'NC 名称',
    `remark` varchar(500) DEFAULT NULL COMMENT '备注',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_basic_pay_method_code (code),
    KEY idx_method_parent (parent_id, deleted, sort_order),
    CONSTRAINT chk_method_category CHECK (category = 1 OR parent_id IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案·付款方式';

-- category 为 1 表示分类，0 表示所属付款方式。分类支持多级，方式只作为叶子。

CREATE TABLE partner_account_change (
    `id` bigint(20) unsigned NOT NULL COMMENT '主键',
    `number` varchar(64) NOT NULL COMMENT '变更单号',
    `supplier` tinyint unsigned NOT NULL COMMENT '供应商身份',
    `archive_id` bigint(20) unsigned NOT NULL COMMENT '往来单位',
    `account_id` bigint(20) unsigned NOT NULL COMMENT '原收款账户',
    `account_version` int unsigned NOT NULL COMMENT '来源版本',
    `before_payee` varchar(160) NOT NULL COMMENT '原户名',
    `before_bank_account` varchar(100) NOT NULL COMMENT '原账号',
    `payee` varchar(160) NOT NULL COMMENT '拟变更户名',
    `bank_account` varchar(100) NOT NULL COMMENT '拟变更账号',
    `image_id` bigint(20) unsigned NOT NULL COMMENT '变更凭据',
    `remark` varchar(500) DEFAULT NULL COMMENT '备注',
    `approved` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '已审核',
    `approved_name` varchar(100) DEFAULT NULL COMMENT '审核人',
    `approved_time` datetime DEFAULT NULL COMMENT '审核时间',
    `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门',
    `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
    `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    `create_time` datetime NOT NULL COMMENT '创建时间',
    `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_account_change_number (number),
    UNIQUE KEY uk_account_change_pending ((IF(approved = 0 AND deleted = 0, account_id, NULL))),
    KEY idx_account_change_dept (department_id, deleted, create_time),
    KEY idx_account_change_user (create_by, deleted, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='往来单位·收款账户变更';

-- supplier 为 1 表示供应商，0 表示加工厂。approved 为 1 表示已审核。
