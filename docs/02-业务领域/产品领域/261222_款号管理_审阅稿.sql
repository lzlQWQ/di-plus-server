-- 产品领域 · 款号管理完整设计（18 张，含一期 8 张及后续款号档案 10 张）
-- 仅供全模块审阅；一期使用 261222_一期产品基础档案.sql，两份脚本不可叠加执行。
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

CREATE TABLE `product_item` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `owner_set_id` bigint(20) unsigned DEFAULT NULL COMMENT '所属套装款号 ID，仅内建子款填写',
  `code_scope` bigint(20) unsigned GENERATED ALWAYS AS (COALESCE(owner_set_id, 0)) STORED COMMENT '款号唯一约束用归属值',
  `code` varchar(64) NOT NULL COMMENT '款号',
  `name` varchar(160) NOT NULL COMMENT '款名',
  `name_en` varchar(200) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(200) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(200) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(200) DEFAULT NULL COMMENT '日文名',
  `set_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '套装标记',
  `split_brand_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '品牌分规格标记',
  `category_id` bigint(20) unsigned DEFAULT NULL COMMENT '款号分类 ID',
  `style_id` bigint(20) unsigned DEFAULT NULL COMMENT '款式风格 ID',
  `design_no` varchar(64) DEFAULT NULL COMMENT '设计款号',
  `designer` varchar(100) DEFAULT NULL COMMENT '设计师',
  `design_description` varchar(1000) DEFAULT NULL COMMENT '设计说明',
  `unit_id` bigint(20) unsigned DEFAULT NULL COMMENT '计量单位字典项 ID',
  `product_year` smallint unsigned DEFAULT NULL COMMENT '产品年份',
  `season_id` bigint(20) unsigned DEFAULT NULL COMMENT '季节字典项 ID',
  `series_id` bigint(20) unsigned DEFAULT NULL COMMENT '系列字典项 ID',
  `wave_id` bigint(20) unsigned DEFAULT NULL COMMENT '波段字典项 ID',
  `gender_id` bigint(20) unsigned DEFAULT NULL COMMENT '适用性别字典项 ID',
  `theme` varchar(100) DEFAULT NULL COMMENT '主题',
  `sample_stage_id` bigint(20) unsigned DEFAULT NULL COMMENT '样衣阶段字典项 ID',
  `size_group_id` bigint(20) unsigned DEFAULT NULL COMMENT '选用的尺码组 ID',
  `production_type` tinyint unsigned DEFAULT NULL COMMENT '生产类型',
  `technologist_id` bigint(20) unsigned DEFAULT NULL COMMENT '工艺师员工 ID',
  `marker_maker_id` bigint(20) unsigned DEFAULT NULL COMMENT '排版师员工 ID',
  `pattern_maker_id` bigint(20) unsigned DEFAULT NULL COMMENT '打版师员工 ID',
  `draftsman_id` bigint(20) unsigned DEFAULT NULL COMMENT '绘图师员工 ID',
  `production_minutes` decimal(18,4) unsigned DEFAULT NULL COMMENT '生产工时（分钟/计量单位）',
  `fabric_series_id` bigint(20) unsigned DEFAULT NULL COMMENT '面料系列字典项 ID',
  `composition_1` varchar(500) DEFAULT NULL COMMENT '成分说明 1',
  `composition_2` varchar(500) DEFAULT NULL COMMENT '成分说明 2',
  `composition_3` varchar(500) DEFAULT NULL COMMENT '成分说明 3',
  `washing` varchar(500) DEFAULT NULL COMMENT '洗涤说明',
  `execution_standard` varchar(200) DEFAULT NULL COMMENT '执行标准',
  `safety_category` varchar(100) DEFAULT NULL COMMENT '安全类别',
  `description` varchar(2000) DEFAULT NULL COMMENT '款号说明',
  `reference_url` varchar(1000) DEFAULT NULL COMMENT '参考链接',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  `tag_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '吊牌价（元）',
  `out_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '出货价（元）',
  `cost_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '成本价（元）',
  `processing_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '指定加工单价（元）',
  `development_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '开发核价（元，手填）',
  `bulk_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '大货核价（元，手填）',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scope_code` (`code_scope`, `code`),
  KEY `idx_owner_list` (`owner_set_id`, `deleted`, `create_time`),
  KEY `idx_category` (`category_id`, `deleted`),
  KEY `idx_style` (`style_id`),
  KEY `idx_size_group` (`size_group_id`),
  CONSTRAINT `ck_product_item_owner` CHECK (owner_set_id IS NULL OR (owner_set_id > 0 AND owner_set_id <> id AND set_flag = 0)),
  CONSTRAINT `ck_product_item_set_flag` CHECK (set_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_split_brand_flag` CHECK (split_brand_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_production_type` CHECK (production_type IN (1, 2, 3)),
  CONSTRAINT `ck_product_item_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号主档';
-- set_flag：0 普通款，1 套装。
-- split_brand_flag：0 不分品牌，1 按品牌生成。
-- production_type：1 自制，2 外发加工，3 外购。
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_item_brand` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `brand_id` bigint(20) unsigned NOT NULL COMMENT '品牌 ID',
  `primary_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '主选标记',
  `primary_item_id` bigint(20) unsigned GENERATED ALWAYS AS (IF(primary_flag = 1 AND deleted = 0, item_id, NULL)) STORED COMMENT '主选唯一约束用款号 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_brand` (`item_id`, `brand_id`),
  UNIQUE KEY `uk_primary_item` (`primary_item_id`),
  KEY `idx_brand_item` (`brand_id`, `item_id`),
  CONSTRAINT `ck_product_item_brand_primary_flag` CHECK (primary_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_brand_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号品牌';
-- primary_flag：0 否，1 是。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_item_customer` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `customer_id` bigint(20) unsigned NOT NULL COMMENT '客户 ID',
  `customer_item_code` varchar(64) DEFAULT NULL COMMENT '客户款号',
  `customer_item_name` varchar(160) DEFAULT NULL COMMENT '客户款名',
  `primary_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '主选标记',
  `primary_item_id` bigint(20) unsigned GENERATED ALWAYS AS (IF(primary_flag = 1 AND deleted = 0, item_id, NULL)) STORED COMMENT '主选唯一约束用款号 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_customer` (`item_id`, `customer_id`),
  UNIQUE KEY `uk_primary_item` (`primary_item_id`),
  KEY `idx_customer_code` (`customer_id`, `customer_item_code`),
  CONSTRAINT `ck_product_item_customer_primary_flag` CHECK (primary_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_customer_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号客户';
-- primary_flag：0 否，1 是。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_item_factory` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `factory_id` bigint(20) unsigned NOT NULL COMMENT '工厂 ID',
  `factory_item_code` varchar(64) DEFAULT NULL COMMENT '该工厂使用的款号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_factory` (`item_id`, `factory_id`),
  KEY `idx_factory_code` (`factory_id`, `factory_item_code`),
  CONSTRAINT `ck_product_item_factory_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号工厂';
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_item_image` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `file_id` bigint(20) unsigned NOT NULL COMMENT '图片文件 ID',
  `image_type` tinyint unsigned NOT NULL COMMENT '图片用途',
  `face_type` tinyint unsigned GENERATED ALWAYS AS (IF(deleted = 0 AND image_type IN (1, 2), image_type, NULL)) STORED COMMENT '正背面唯一约束用图片类型',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_file` (`item_id`, `file_id`),
  UNIQUE KEY `uk_item_face` (`item_id`, `face_type`),
  KEY `idx_item_sort` (`item_id`, `sort_order`),
  CONSTRAINT `ck_product_item_image_image_type` CHECK (image_type IN (1, 2, 3)),
  CONSTRAINT `ck_product_item_image_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款号图片';
-- image_type：1 正面，2 背面，3 其他。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_item_color` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `color_id` bigint(20) unsigned DEFAULT NULL COMMENT '来源颜色 ID',
  `code` varchar(64) NOT NULL COMMENT '本款色号',
  `name` varchar(160) NOT NULL COMMENT '本款色名',
  `name_en` varchar(500) DEFAULT NULL COMMENT '英文名',
  `name_tw` varchar(500) DEFAULT NULL COMMENT '繁体中文名',
  `name_vi` varchar(500) DEFAULT NULL COMMENT '越南语名',
  `name_ja` varchar(500) DEFAULT NULL COMMENT '日文名',
  `customer_color_code` varchar(64) DEFAULT NULL COMMENT '客户色号',
  `customer_color_name` varchar(160) DEFAULT NULL COMMENT '客户色名',
  `lining_color_code` varchar(64) DEFAULT NULL COMMENT '内胆色号',
  `lining_color_name` varchar(160) DEFAULT NULL COMMENT '内胆色名',
  `image_file_id` bigint(20) unsigned DEFAULT NULL COMMENT '色图文件 ID',
  `garment_file_id` bigint(20) unsigned DEFAULT NULL COMMENT '成衣图文件 ID',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_code` (`item_id`, `code`),
  KEY `idx_item_sort` (`item_id`, `sort_order`),
  KEY `idx_source` (`color_id`),
  CONSTRAINT `ck_product_item_color_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_color_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款色';
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_item_size` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `size_id` bigint(20) unsigned DEFAULT NULL COMMENT '来源尺码 ID',
  `code` varchar(64) NOT NULL COMMENT '本款尺码编码',
  `name` varchar(160) NOT NULL COMMENT '本款尺码名称',
  `size_spec` varchar(100) DEFAULT NULL COMMENT '本款号型',
  `cup_model` varchar(32) DEFAULT NULL COMMENT '本款杯型',
  `piece_weight` decimal(18,4) unsigned DEFAULT NULL COMMENT '单件重量（克）',
  `carton_weight` decimal(18,4) unsigned DEFAULT NULL COMMENT '整箱重量（克）',
  `pieces_per_carton` int unsigned DEFAULT NULL COMMENT '每箱件数',
  `out_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '尺码出货价（元）',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_code` (`item_id`, `code`),
  UNIQUE KEY `uk_item_name` (`item_id`, `name`),
  KEY `idx_item_sort` (`item_id`, `sort_order`),
  KEY `idx_source` (`size_id`),
  CONSTRAINT `ck_product_item_size_carton` CHECK (pieces_per_carton > 0),
  CONSTRAINT `ck_product_item_size_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_item_size_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：款码';
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_sku` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID',
  `item_color_id` bigint(20) unsigned NOT NULL COMMENT '款色 ID',
  `item_size_id` bigint(20) unsigned NOT NULL COMMENT '款码 ID',
  `item_brand_id` bigint(20) unsigned DEFAULT NULL COMMENT '款号品牌关系 ID，分品牌时填写',
  `brand_scope` bigint(20) unsigned GENERATED ALWAYS AS (COALESCE(item_brand_id, 0)) STORED COMMENT '规格唯一约束用品牌关系值',
  `barcode` varchar(64) NOT NULL COMMENT '条码',
  `tag_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '吊牌价（元）',
  `out_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '出货价（元）',
  `cost_price` decimal(18,4) unsigned DEFAULT NULL COMMENT '成本价（元）',
  `price_approved_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '规格价格审核状态',
  `disabled_flag` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '停用状态',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_spec` (`item_id`, `item_color_id`, `item_size_id`, `brand_scope`),
  UNIQUE KEY `uk_barcode` (`barcode`),
  KEY `idx_size` (`item_size_id`),
  KEY `idx_brand` (`item_brand_id`),
  CONSTRAINT `ck_product_sku_brand` CHECK (item_brand_id > 0),
  CONSTRAINT `ck_product_sku_price_approved_flag` CHECK (price_approved_flag IN (0, 1)),
  CONSTRAINT `ck_product_sku_disabled_flag` CHECK (disabled_flag IN (0, 1)),
  CONSTRAINT `ck_product_sku_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：货品规格';
-- price_approved_flag：0 未审核，1 已审核。
-- disabled_flag：0 启用，1 停用。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_set_part` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `set_item_id` bigint(20) unsigned NOT NULL COMMENT '套装款号 ID',
  `child_item_id` bigint(20) unsigned NOT NULL COMMENT '子款款号 ID',
  `quantity` int unsigned NOT NULL COMMENT '每套用量（子款计量单位）',
  `primary_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '主件标记',
  `primary_set_id` bigint(20) unsigned GENERATED ALWAYS AS (IF(primary_flag = 1 AND deleted = 0, set_item_id, NULL)) STORED COMMENT '主件唯一约束用套装 ID',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_set_child` (`set_item_id`, `child_item_id`),
  UNIQUE KEY `uk_primary_set` (`primary_set_id`),
  KEY `idx_child` (`child_item_id`),
  CONSTRAINT `ck_product_set_part_distinct_item` CHECK (set_item_id <> child_item_id),
  CONSTRAINT `ck_product_set_part_quantity` CHECK (quantity > 0),
  CONSTRAINT `ck_product_set_part_primary_flag` CHECK (primary_flag IN (0, 1)),
  CONSTRAINT `ck_product_set_part_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：套装组成';
-- primary_flag：0 否，1 是。
-- deleted：0 有效，1 已删除。

CREATE TABLE `product_set_sku` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `set_sku_id` bigint(20) unsigned NOT NULL COMMENT '套装 SKU 的 ID',
  `part_id` bigint(20) unsigned NOT NULL COMMENT '套装组成行 ID',
  `child_sku_id` bigint(20) unsigned NOT NULL COMMENT '实际子 SKU 的 ID',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_set_sku_part` (`set_sku_id`, `part_id`),
  KEY `idx_part` (`part_id`),
  KEY `idx_child` (`child_sku_id`),
  CONSTRAINT `ck_product_set_sku_distinct_sku` CHECK (set_sku_id <> child_sku_id),
  CONSTRAINT `ck_product_set_sku_deleted` CHECK (deleted IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='款号管理模块：套装规格对照';
-- deleted：0 有效，1 已删除。
