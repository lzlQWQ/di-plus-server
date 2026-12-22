-- 产品领域 · 一期产品基础档案（5 个菜单、8 张表）
-- 仅供一期手工审阅；261222_款号管理_审阅稿.sql 已包含以下表，两份脚本不可叠加执行。
-- 作者：lzl
-- 目标库 di_plus，MySQL 8.0.16 及以上。建表前核对库名和同名表，不可重复执行。

CREATE TABLE `product_category` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `parent_id` bigint(20) unsigned DEFAULT NULL COMMENT '父分类 ID，根节点为空',
  `code` varchar(64) NOT NULL COMMENT '分类编码',
  `name` varchar(160) NOT NULL COMMENT '分类名称',
  `name_en` varchar(500) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(500) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(500) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(500) DEFAULT NULL COMMENT '日文名',
  `name_en_abbr` varchar(50) DEFAULT NULL COMMENT '英文简称',
  `customized_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '定制标记',
  `industry_code` varchar(20) DEFAULT NULL COMMENT '行业编码',
  `execution_standard` varchar(200) DEFAULT NULL COMMENT '执行标准文本',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_parent_sort` (`parent_id`, `sort_order`),
  CONSTRAINT `ck_product_category_parent` CHECK (parent_id IS NULL OR (parent_id > 0 AND parent_id <> id)),
  CONSTRAINT `ck_product_category_customized_flag` CHECK (customized_flag IN (0, 1)),
  CONSTRAINT `ck_product_category_industry_code` CHECK (industry_code IN ('F', 'X', 'Z')),
  CONSTRAINT `ck_product_category_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号分类';
-- customized_flag：0 否，1 是。
-- industry_code：F 服装，X 鞋，Z 装备。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_category_external_code` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `category_id` bigint(20) unsigned NOT NULL COMMENT '款号分类 ID',
  `external_code` varchar(200) NOT NULL COMMENT '外部编码',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_external_code` (`external_code`),
  KEY `idx_category` (`category_id`, `deleted`),
  CONSTRAINT `ck_product_category_external_code_one_code` CHECK (CHAR_LENGTH(TRIM(external_code)) > 0 AND INSTR(external_code, ',') = 0 AND INSTR(external_code, '，') = 0),
  CONSTRAINT `ck_product_category_external_code_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：分类外部编码';
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_style` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `name` varchar(160) NOT NULL COMMENT '风格名称',
  `work_minutes` decimal(18,4) unsigned DEFAULT NULL COMMENT '参考工时（分钟/件）',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name` (`name`),
  CONSTRAINT `ck_product_style_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款式风格';
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_brand` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `code` varchar(64) NOT NULL COMMENT '品牌编码',
  `name` varchar(160) NOT NULL COMMENT '品牌名称',
  `name_en` varchar(200) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(200) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(200) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(200) DEFAULT NULL COMMENT '日文名',
  `tianxin_code` varchar(64) DEFAULT NULL COMMENT '天心代码',
  `gross_margin_rate` decimal(7,4) unsigned DEFAULT NULL COMMENT '目标毛利率（%）',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  UNIQUE KEY `uk_name` (`name`),
  CONSTRAINT `ck_product_brand_margin` CHECK (gross_margin_rate <= 100),
  CONSTRAINT `ck_product_brand_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_brand_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：品牌档案';
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_color_category` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `parent_id` bigint(20) unsigned DEFAULT NULL COMMENT '父分类 ID，根节点为空',
  `code` varchar(64) DEFAULT NULL COMMENT '分类编码，仅根分类可空',
  `name` varchar(160) NOT NULL COMMENT '分类名称',
  `name_en` varchar(500) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(500) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(500) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(500) DEFAULT NULL COMMENT '日文名',
  `thread_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '线色分类标记',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `root_key` tinyint unsigned GENERATED ALWAYS AS (IF(parent_id IS NULL, 1, NULL)) STORED COMMENT '根分类唯一约束标记',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  UNIQUE KEY `uk_root` (`root_key`),
  KEY `idx_parent_sort` (`parent_id`, `sort_order`),
  CONSTRAINT `ck_product_color_category_parent` CHECK (parent_id IS NULL OR (parent_id > 0 AND parent_id <> id)),
  CONSTRAINT `ck_product_color_category_code` CHECK ((parent_id IS NULL AND code IS NULL) OR (code IS NOT NULL AND CHAR_LENGTH(TRIM(code)) > 0)),
  CONSTRAINT `ck_product_color_category_thread_flag` CHECK (thread_flag IN (0, 1)),
  CONSTRAINT `ck_product_color_category_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：颜色分类';
-- thread_flag：0 否，1 是。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_color` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `category_id` bigint(20) unsigned NOT NULL COMMENT '颜色分类 ID',
  `code` varchar(64) NOT NULL COMMENT '颜色编码',
  `name` varchar(160) NOT NULL COMMENT '颜色名称',
  `name_en` varchar(500) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(500) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(500) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(500) DEFAULT NULL COMMENT '日文名',
  `customer_color_code` varchar(64) DEFAULT NULL COMMENT '客户色号',
  `customer_color_name` varchar(160) DEFAULT NULL COMMENT '客户色名',
  `image_file_id` bigint(20) unsigned DEFAULT NULL COMMENT '色图文件 ID',
  `common_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '常用色标记',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `approved_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '颜色审核状态',
  `approved_by` bigint(20) unsigned DEFAULT NULL COMMENT '审核人 ID',
  `approved_time` datetime DEFAULT NULL COMMENT '审核时间',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_category_code_name` (`category_id`, `code`, `name`),
  KEY `idx_category_sort` (`category_id`, `sort_order`),
  KEY `idx_pick` (`disabled_flag`, `approved_flag`, `common_flag`, `sort_order`),
  CONSTRAINT `ck_product_color_approval` CHECK ((approved_flag = 0 AND approved_by IS NULL AND approved_time IS NULL) OR (approved_flag = 1 AND approved_by IS NOT NULL AND approved_time IS NOT NULL)),
  CONSTRAINT `ck_product_color_common_flag` CHECK (common_flag IN (0, 1)),
  CONSTRAINT `ck_product_color_approved_flag` CHECK (approved_flag IN (0, 1)),
  CONSTRAINT `ck_product_color_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_color_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：颜色档案';
-- common_flag：0 否，1 是。
-- approved_flag：0 未审核，1 已审核。
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_size_group` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `code` varchar(64) NOT NULL COMMENT '组编码',
  `name` varchar(160) NOT NULL COMMENT '组名称',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  UNIQUE KEY `uk_name` (`name`),
  CONSTRAINT `ck_product_size_group_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_size_group_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：尺码组';
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_size` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `group_id` bigint(20) unsigned NOT NULL COMMENT '尺码组 ID',
  `code` varchar(64) NOT NULL COMMENT '尺码编码',
  `name` varchar(160) NOT NULL COMMENT '尺码名称',
  `alias_name` varchar(100) DEFAULT NULL COMMENT '尺码别名',
  `size_spec` varchar(100) DEFAULT NULL COMMENT '号型',
  `cup_model` varchar(32) DEFAULT NULL COMMENT '杯型',
  `model_1` varchar(100) DEFAULT NULL COMMENT '型号 1',
  `model_2` varchar(100) DEFAULT NULL COMMENT '型号 2',
  `model_3` varchar(100) DEFAULT NULL COMMENT '型号 3',
  `model_4` varchar(100) DEFAULT NULL COMMENT '型号 4',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_group_code` (`group_id`, `code`),
  UNIQUE KEY `uk_group_name` (`group_id`, `name`),
  KEY `idx_group_sort` (`group_id`, `sort_order`),
  CONSTRAINT `ck_product_size_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_size_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：尺码档案';
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。
