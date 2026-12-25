-- 产品基础档案、款工艺路线与物料超数控制 · 建表增量（9 张新表，MySQL 8.0.16 及以上）
-- 作者：lzl
-- 目标库：di_plus（沿用全量快照基线 20261223.07 及后续版本至 20261224.25 后顺序执行，不含删表语句，不可重复执行）。
-- 新增表：product_suit_part（套装部位档案）、product_craft_category（工艺说明分类）、product_craft（工艺说明）、
--        product_size_part_category（尺寸部位分类）、product_size_part（尺寸部位档案）、product_size_part_value（尺寸部位尺码与跳码明细）、
--        product_item_route_header（款工艺路线审核头）、product_item_route（款工艺路线）、material_overage_control（物料超数控制）。

CREATE TABLE `product_suit_part` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `code` varchar(50) NOT NULL COMMENT '套装部位编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否系统自动编号',
  `name` varchar(100) NOT NULL COMMENT '套装部位名称',
  `name_en` varchar(200) NOT NULL DEFAULT '' COMMENT '英文名称',
  `name_tw` varchar(200) NOT NULL DEFAULT '' COMMENT '繁体名称',
  `name_vi` varchar(200) NOT NULL DEFAULT '' COMMENT '越南名称',
  `name_ja` varchar(200) NOT NULL DEFAULT '' COMMENT '日本名称',
  `remark` varchar(500) NOT NULL DEFAULT '' COMMENT '备注',
  `active_code` varchar(50) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN code ELSE NULL END) STORED COMMENT '有效编码',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_code` (`active_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案模块：套装部位档案';
-- auto_code：0手工或导入填写，1系统自动生成。
-- deleted：0有效，1已删除。

CREATE TABLE `product_craft_category` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `parent_id` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '上级分类 ID（0 为顶级）',
  `code` varchar(50) NOT NULL COMMENT '分类编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否系统自动编号',
  `name` varchar(100) NOT NULL COMMENT '分类名称',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '同级排序号',
  `remark` varchar(500) NOT NULL DEFAULT '' COMMENT '备注',
  `active_code` varchar(50) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN code ELSE NULL END) STORED COMMENT '有效编码',
  `active_parent_name` varchar(125) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN CONCAT(parent_id, ':', name) ELSE NULL END) STORED COMMENT '同上级有效名称',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_code` (`active_code`),
  UNIQUE KEY `uk_active_parent_name` (`active_parent_name`),
  KEY `idx_parent_sort` (`parent_id`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案模块：工艺说明分类';
-- auto_code：0手工或导入填写，1系统自动生成。
-- deleted：0有效，1已删除。

CREATE TABLE `product_craft` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `category_id` bigint(20) unsigned NOT NULL COMMENT '所属工艺说明分类 ID',
  `code` varchar(50) NOT NULL COMMENT '工艺说明编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否系统自动编号',
  `name` varchar(100) NOT NULL COMMENT '工艺说明名称',
  `description` varchar(2000) NOT NULL DEFAULT '' COMMENT '工艺描述',
  `image_file_ids` json DEFAULT NULL COMMENT '受保护工艺图片文件 ID 有序数组',
  `attachment_file_ids` json DEFAULT NULL COMMENT '受保护工艺附件文件 ID 有序数组',
  `remark` varchar(500) NOT NULL DEFAULT '' COMMENT '备注',
  `active_code` varchar(50) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN code ELSE NULL END) STORED COMMENT '有效编码',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_code` (`active_code`),
  KEY `idx_category_id` (`category_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案模块：工艺说明';
-- auto_code：0手工或导入填写，1系统自动生成。
-- deleted：0有效，1已删除。

CREATE TABLE `product_size_part_category` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `parent_id` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '上级分类 ID（0 为顶级）',
  `code` varchar(50) NOT NULL COMMENT '分类编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否系统自动编号',
  `name` varchar(100) NOT NULL COMMENT '分类名称',
  `size_group_id` bigint(20) unsigned DEFAULT NULL COMMENT '关联尺码组 ID',
  `base_size_id` bigint(20) unsigned DEFAULT NULL COMMENT '基准尺码 ID',
  `detail_skip_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否开启明细跳码',
  `front_image_file_id` bigint(20) unsigned DEFAULT NULL COMMENT '正面测量示意图受保护文件 ID',
  `back_image_file_id` bigint(20) unsigned DEFAULT NULL COMMENT '背面测量示意图受保护文件 ID',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '同级排序号',
  `remark` varchar(500) NOT NULL DEFAULT '' COMMENT '备注',
  `active_code` varchar(50) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN code ELSE NULL END) STORED COMMENT '有效编码',
  `active_parent_name` varchar(125) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN CONCAT(parent_id, ':', name) ELSE NULL END) STORED COMMENT '同上级有效名称',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_code` (`active_code`),
  UNIQUE KEY `uk_active_parent_name` (`active_parent_name`),
  KEY `idx_parent_sort` (`parent_id`, `sort_order`),
  KEY `idx_size_group_id` (`size_group_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案模块：尺寸部位分类';
-- auto_code：0手工或导入填写，1系统自动生成。
-- detail_skip_flag：0否，1是。
-- deleted：0有效，1已删除。

CREATE TABLE `product_size_part` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `category_id` bigint(20) unsigned NOT NULL COMMENT '所属尺寸部位分类 ID',
  `code` varchar(50) NOT NULL COMMENT '尺寸部位编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否系统自动编号',
  `name` varchar(100) NOT NULL COMMENT '尺寸部位名称',
  `unit` varchar(50) NOT NULL DEFAULT 'cm' COMMENT '计量单位',
  `measure_method` varchar(200) NOT NULL DEFAULT '' COMMENT '测量方法',
  `positive_error` decimal(10,4) DEFAULT NULL COMMENT '正误差（允许负值）',
  `negative_error` decimal(10,4) DEFAULT NULL COMMENT '负误差（允许负值）',
  `error_text` varchar(100) NOT NULL DEFAULT '' COMMENT '误差文本',
  `permissible_tolerance` varchar(100) NOT NULL DEFAULT '' COMMENT '允许公差',
  `pre_skip_rule` decimal(10,4) DEFAULT NULL COMMENT '前跳规则（允许负值）',
  `next_skip_rule` decimal(10,4) DEFAULT NULL COMMENT '后跳规则（允许负值）',
  `location_remark` varchar(500) NOT NULL DEFAULT '' COMMENT '位置备注',
  `measure_image_file_id` bigint(20) unsigned DEFAULT NULL COMMENT '测量图受保护文件 ID',
  `status` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '启停状态',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '分类内排序号',
  `active_category_code` varchar(80) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN CONCAT(category_id, ':', code) ELSE NULL END) STORED COMMENT '分类内有效编码',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_category_code` (`active_category_code`),
  KEY `idx_category_sort` (`category_id`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案模块：尺寸部位档案';
-- auto_code：0手工或导入填写，1系统自动生成。
-- status：0停用，1启用。
-- deleted：0有效，1已删除。

CREATE TABLE `product_size_part_value` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `size_part_id` bigint(20) unsigned NOT NULL COMMENT '所属尺寸部位 ID',
  `size_id` bigint(20) unsigned NOT NULL COMMENT '关联尺码 ID',
  `size_value` decimal(10,4) unsigned DEFAULT NULL COMMENT '尺寸值',
  `skip_value` decimal(10,4) DEFAULT NULL COMMENT '明细跳码值（允许负档差）',
  `active_part_size` varchar(64) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN CONCAT(size_part_id, ':', size_id) ELSE NULL END) STORED COMMENT '有效部位尺码键',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_part_size` (`active_part_size`),
  KEY `idx_size_part_id` (`size_part_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案模块：尺寸部位尺码与跳码明细';
-- deleted：0有效，1已删除。

CREATE TABLE `product_item_route_header` (
  `item_id` bigint(20) unsigned NOT NULL COMMENT '款号 ID（主键，1:1 关联 product_item.id）',
  `check_state` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '审核状态',
  `check_by` bigint(20) unsigned DEFAULT NULL COMMENT '审核人 ID',
  `check_time` datetime DEFAULT NULL COMMENT '审核时间',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`item_id`),
  KEY `idx_check_state` (`check_state`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案模块：款工艺路线审核头';
-- check_state：0未审核，1已审核。

CREATE TABLE `product_item_route` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '所属款号 ID',
  `sub_item_id` bigint(20) unsigned DEFAULT NULL COMMENT '套装子款号 ID（非套装为空）',
  `outsource_id` bigint(20) unsigned NOT NULL COMMENT '外发工序 ID',
  `factory_id` bigint(20) unsigned DEFAULT NULL COMMENT '加工厂 ID',
  `part_id` bigint(20) unsigned DEFAULT NULL COMMENT '工序部位 ID',
  `pattern_code` varchar(100) NOT NULL DEFAULT '' COMMENT '花型编码',
  `pattern_name` varchar(200) NOT NULL DEFAULT '' COMMENT '花型名称',
  `currency_id` bigint(20) unsigned DEFAULT NULL COMMENT '币种 ID',
  `exchange_rate` decimal(24,10) unsigned DEFAULT NULL COMMENT '汇率',
  `original_price` decimal(12,4) unsigned DEFAULT NULL COMMENT '原币单价',
  `price` decimal(12,4) unsigned DEFAULT NULL COMMENT '本币工价',
  `other_cost` decimal(12,4) unsigned DEFAULT NULL COMMENT '其他费用',
  `color_ids` json DEFAULT NULL COMMENT '成衣款色 ID 有序数组',
  `craft_remark` varchar(1000) NOT NULL DEFAULT '' COMMENT '工艺说明',
  `remark` varchar(500) NOT NULL DEFAULT '' COMMENT '备注',
  `image_file_ids` json DEFAULT NULL COMMENT '受保护工艺图文件 ID 有序数组',
  `color_image_file_ids` json DEFAULT NULL COMMENT '受保护颜色图示文件 ID 有序数组',
  `position_image_file_ids` json DEFAULT NULL COMMENT '受保护位置图文件 ID 有序数组',
  `attachment_file_ids` json DEFAULT NULL COMMENT '受保护附件文件 ID 有序数组',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '序号',
  `active_route_key` varchar(200) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN CONCAT(item_id, ':', COALESCE(sub_item_id, 0), ':', outsource_id, ':', COALESCE(part_id, 0), ':', pattern_code) ELSE NULL END) STORED COMMENT '同款有效五元组唯一键',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_route_key` (`active_route_key`),
  KEY `idx_item_sort` (`item_id`, `sort_order`),
  KEY `idx_outsource_id` (`outsource_id`),
  KEY `idx_part_id` (`part_id`),
  KEY `idx_factory_id` (`factory_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='产品档案模块：款工艺路线';
-- deleted：0有效，1已删除。

CREATE TABLE `material_overage_control` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `bill_type` tinyint unsigned NOT NULL COMMENT '控制主体',
  `provider_id` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '供应商 ID（0 表示不按供应商）',
  `mate_type` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '物料维度',
  `material_id` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '物料 ID（0 表示全物料或按分类）',
  `category_id` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '物料分类 ID（0 表示按物料或全物料）',
  `data_type` tinyint unsigned NOT NULL COMMENT '单据类别',
  `super_number_type` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '超数类型',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '序号',
  `min_qty` decimal(14,4) unsigned DEFAULT NULL COMMENT '最小数量（不包含）',
  `max_qty` decimal(14,4) unsigned DEFAULT NULL COMMENT '最大数量（包含）',
  `control_type` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '控制方式',
  `over_rate` decimal(10,4) unsigned DEFAULT NULL COMMENT '超数率（%）',
  `over_qty` decimal(14,4) unsigned DEFAULT NULL COMMENT '超数值',
  `over_limit` decimal(14,4) unsigned DEFAULT NULL COMMENT '超数上限',
  `remark` varchar(500) NOT NULL DEFAULT '' COMMENT '备注',
  `check_state` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '审核状态',
  `check_by` bigint(20) unsigned DEFAULT NULL COMMENT '审核人 ID',
  `check_time` datetime DEFAULT NULL COMMENT '审核时间',
  `active_exact_range_key` varchar(180) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN CONCAT(bill_type, ':', provider_id, ':', mate_type, ':', material_id, ':', category_id, ':', data_type, ':', COALESCE(CAST(min_qty AS CHAR), 'NULL'), ':', COALESCE(CAST(max_qty AS CHAR), 'NULL')) ELSE NULL END) STORED COMMENT '同维度有效精确边界唯一键',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_exact_range` (`active_exact_range_key`),
  KEY `idx_dimension` (`bill_type`, `provider_id`, `mate_type`, `material_id`, `category_id`, `data_type`, `deleted`),
  KEY `idx_material_id` (`material_id`, `deleted`),
  KEY `idx_category_id` (`category_id`, `deleted`),
  KEY `idx_provider_id` (`provider_id`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料管理模块：物料超数控制';
-- bill_type：1供应商，2物料。
-- mate_type：1按物料，2按物料分类。
-- data_type：1面料采购，2辅料采购，3面料入库，4辅料入库，5面料出库，6辅料出库，7外协领面料单，8外协领辅料单，9加工领面料，10加工领辅料，11加工面料入库单，12加工辅料入库单。
-- super_number_type：1按明细数量，2按分类合计，3按明细汇总。
-- control_type：1物料数量，2比例，3订单数量。
-- check_state：0待审核，1已审核。
-- deleted：0有效，1已删除。
