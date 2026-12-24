-- 工序档案领域 · 建表增量（6 张新表，MySQL 8.0.16 及以上）
-- 作者：lzl
-- 目标库：di_plus（沿用全量快照基线 20261223.07 及后续版本至 20261223.21 后追加执行，不含删表语句，不可重复执行）。
-- 新增表：process_group（工序组档案）、process_category（工序分类）、process_operation（工序档案）、
--        process_operation_part（工序与部位关联表）、process_part（部位档案）、process_outsource（外发工序档案）。

CREATE TABLE `process_group` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `code` varchar(64) NOT NULL COMMENT '工序组编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否系统自动编号',
  `name` varchar(100) NOT NULL COMMENT '工序组名称',
  `name_en` varchar(100) DEFAULT NULL COMMENT '英文名称',
  `name_tw` varchar(100) DEFAULT NULL COMMENT '繁体名称',
  `name_vi` varchar(100) DEFAULT NULL COMMENT '越南名称',
  `name_ja` varchar(100) DEFAULT NULL COMMENT '日本名称',
  `type` tinyint unsigned DEFAULT NULL COMMENT '工序组类型',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '排序号',
  `is_hanging` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否吊挂',
  `is_default_group_default_op` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '默认工序组默认工序',
  `logistics_point` tinyint unsigned DEFAULT NULL COMMENT '物流点',
  `is_sewing_price` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否产量计划车缝价',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `active_code` varchar(64) GENERATED ALWAYS AS (IF(deleted = 0, code, NULL)) STORED COMMENT '有效编码',
  `active_name` varchar(100) GENERATED ALWAYS AS (IF(deleted = 0, name, NULL)) STORED COMMENT '有效名称',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_code` (`active_code`),
  UNIQUE KEY `uk_active_name` (`active_name`),
  KEY `idx_deleted_sort` (`deleted`, `sort_order`, `create_time` DESC, `id` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='工序档案模块：工序组档案';
-- auto_code：0手工或导入填写，1系统自动生成。
-- type：1裁剪，2车缝，3尾部（不含洗水）。
-- logistics_point：0模板，1零部件，2充绒，3无线外，4压标，5组装。
-- is_hanging、is_default_group_default_op、is_sewing_price：0否，1是。
-- deleted：0有效，1已删除。

CREATE TABLE `process_category` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `parent_id` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '上级分类 ID（0 为顶级）',
  `code` varchar(64) NOT NULL COMMENT '分类编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否系统自动编号',
  `name` varchar(100) NOT NULL COMMENT '分类名称',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '同级排序号',
  `is_sample_ie` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否样衣工序',
  `is_sample_add_ie` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否样衣额外工序',
  `department_ids` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '关联部门 ID 有序数组',
  `item_ids` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '关联款号 ID 有序数组',
  `item_category_ids` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '关联款号分类 ID 有序数组',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `active_code` varchar(64) GENERATED ALWAYS AS (IF(deleted = 0, code, NULL)) STORED COMMENT '有效编码',
  `active_parent_name` varchar(130) GENERATED ALWAYS AS (IF(deleted = 0, CONCAT(parent_id, ':', name), NULL)) STORED COMMENT '同级有效名称',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_code` (`active_code`),
  UNIQUE KEY `uk_active_parent_name` (`active_parent_name`),
  KEY `idx_parent_sort` (`deleted`, `parent_id`, `sort_order`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='工序档案模块：工序分类';
-- auto_code：0手工或导入填写，1系统自动生成。
-- is_sample_ie、is_sample_add_ie：0否，1是。
-- deleted：0有效，1已删除。

CREATE TABLE `process_operation` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `category_id` bigint(20) unsigned NOT NULL COMMENT '所属工序分类 ID',
  `group_id` bigint(20) unsigned NOT NULL COMMENT '所属工序组 ID',
  `code` varchar(64) NOT NULL COMMENT '工序编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否系统自动编号',
  `name` varchar(200) NOT NULL COMMENT '工序名称',
  `name_en` varchar(200) DEFAULT NULL COMMENT '英文名称',
  `name_tw` varchar(200) DEFAULT NULL COMMENT '繁体名称',
  `name_vi` varchar(200) DEFAULT NULL COMMENT '越南名称',
  `name_ja` varchar(200) DEFAULT NULL COMMENT '日本名称',
  `operation_mark` varchar(50) DEFAULT NULL COMMENT '工序代码',
  `benchmark_price` decimal(10,4) unsigned DEFAULT NULL COMMENT '基准单价',
  `operation_price` decimal(10,4) unsigned DEFAULT NULL COMMENT '工序单价',
  `price` decimal(10,4) unsigned DEFAULT NULL COMMENT '工价',
  `dozen_price` decimal(10,2) unsigned DEFAULT NULL COMMENT '打单价',
  `work_hours` decimal(14,6) unsigned DEFAULT NULL COMMENT '工时',
  `input_price_type` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '工价录入方式',
  `craft` varchar(500) DEFAULT NULL COMMENT '工艺指示',
  `craft_en` varchar(500) DEFAULT NULL COMMENT '工艺指示（英文）',
  `process_desc` varchar(200) DEFAULT NULL COMMENT '工艺描述',
  `pre_operation_id` bigint(20) unsigned DEFAULT NULL COMMENT '前置工序 ID',
  `send_type` tinyint unsigned DEFAULT NULL COMMENT '交接点',
  `group_completion` varchar(8) DEFAULT NULL COMMENT '分组完工',
  `qty_source` tinyint unsigned DEFAULT NULL COMMENT '数量来源',
  `seam_allowance` decimal(10,2) unsigned DEFAULT NULL COMMENT '止口',
  `using_needle` int unsigned DEFAULT NULL COMMENT '用针',
  `needle_count` varchar(50) DEFAULT NULL COMMENT '针数',
  `upper_bottom_thread` varchar(50) DEFAULT NULL COMMENT '面线/底线',
  `is_group_last` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '组末工序',
  `is_inspect` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '检验工序',
  `is_whole_bed_complete` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '整床完工',
  `is_whole_order_complete` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '整单完工',
  `is_cut` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '裁剪工序',
  `is_key_operation` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '关键工序',
  `is_final_operation` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '最末工序',
  `is_offline` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '线外工序',
  `is_matching_cut` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '配套裁剪',
  `is_default_operation` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '默认工序',
  `is_knitting` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '织造工序',
  `is_big_package` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '大包工序',
  `is_online` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '上线工序',
  `is_edit_price` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '编辑单价',
  `is_gst_issued` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否 GST 下发',
  `has_video` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否有视频',
  `is_special` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '特殊工序',
  `is_generate_fabric_out` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '生成面料出库单',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '分类内排序号',
  `status` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '启停状态',
  `check_state` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '审核状态',
  `check_by` bigint(20) unsigned DEFAULT NULL COMMENT '审核人 ID',
  `check_time` datetime DEFAULT NULL COMMENT '审核时间',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `active_code` varchar(64) GENERATED ALWAYS AS (IF(deleted = 0, code, NULL)) STORED COMMENT '有效编码',
  `active_group_last_key` varchar(64) GENERATED ALWAYS AS (IF(deleted = 0 AND is_group_last = 1, CONCAT(category_id, ':', group_id), NULL)) STORED COMMENT '同分类同工序组有效组末键',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_code` (`active_code`),
  UNIQUE KEY `uk_active_group_last` (`active_group_last_key`),
  KEY `idx_category_sort` (`deleted`, `category_id`, `sort_order`, `create_time` DESC, `id` DESC),
  KEY `idx_group` (`deleted`, `group_id`),
  KEY `idx_pre_operation` (`deleted`, `pre_operation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='工序档案模块：工序档案';
-- auto_code：0手工或导入填写，1系统自动生成。
-- input_price_type：0单价调整幅度，1录入单价，2单价调整比例，3倍率。
-- send_type：3车缝，4外发加工，5尾部。
-- group_completion：zj专机，zt整烫，wc尾查，bz包装。
-- qty_source：0版单裤筒数量。
-- is_group_last、is_inspect、is_whole_bed_complete、is_whole_order_complete、is_cut、is_key_operation、is_final_operation、is_offline、is_matching_cut、is_default_operation、is_knitting、is_big_package、is_online、is_edit_price、is_gst_issued、has_video、is_special、is_generate_fabric_out：0否，1是。
-- status：0停用，1启用。
-- check_state：0未审核，1已审核。
-- deleted：0有效，1已删除。

CREATE TABLE `process_operation_part` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `operation_id` bigint(20) unsigned NOT NULL COMMENT '工序 ID',
  `part_id` bigint(20) unsigned NOT NULL COMMENT '部位 ID',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '工序内选择顺序',
  `active_rel_key` varchar(64) GENERATED ALWAYS AS (IF(deleted = 0, CONCAT(operation_id, ':', part_id), NULL)) STORED COMMENT '有效关联键',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_rel` (`active_rel_key`),
  KEY `idx_operation` (`deleted`, `operation_id`, `sort_order`),
  KEY `idx_part` (`deleted`, `part_id`, `operation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='工序档案模块：工序与部位关联';
-- deleted：0有效，1已删除。

CREATE TABLE `process_part` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `part_type` tinyint unsigned NOT NULL COMMENT '部位类型',
  `parent_id` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '上级部位 ID（0 为顶级）',
  `code` varchar(64) NOT NULL COMMENT '部位编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否系统自动编号',
  `short_code` varchar(30) DEFAULT NULL COMMENT '编码简称',
  `name` varchar(100) NOT NULL COMMENT '部位名称',
  `name_en` varchar(200) DEFAULT NULL COMMENT '英文名称',
  `name_tw` varchar(200) DEFAULT NULL COMMENT '繁体名称',
  `name_vi` varchar(200) DEFAULT NULL COMMENT '越南名称',
  `name_ja` varchar(200) DEFAULT NULL COMMENT '日本名称',
  `default_operation_id` bigint(20) unsigned DEFAULT NULL COMMENT '默认工序 ID',
  `is_accessory_bom_part` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否为辅料 BOM 默认部位',
  `part_identification` tinyint unsigned DEFAULT NULL COMMENT '部位标识',
  `sort_order` int unsigned NOT NULL DEFAULT 0 COMMENT '同级排序号',
  `status` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '启停状态',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `active_type_code` varchar(80) GENERATED ALWAYS AS (IF(deleted = 0, CONCAT(part_type, ':', code), NULL)) STORED COMMENT '同类型有效编码',
  `active_type_parent_name` varchar(150) GENERATED ALWAYS AS (IF(deleted = 0, CONCAT(part_type, ':', parent_id, ':', name), NULL)) STORED COMMENT '同类型同级有效名称',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_type_code` (`active_type_code`),
  UNIQUE KEY `uk_active_type_parent_name` (`active_type_parent_name`),
  KEY `idx_type_parent_sort` (`deleted`, `part_type`, `parent_id`, `sort_order`, `id`),
  KEY `idx_default_op` (`deleted`, `default_operation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='工序档案模块：部位档案';
-- part_type：1裁床部位，2工序部位，3来料部位，5整件部位。
-- auto_code：0手工或导入填写，1系统自动生成。
-- is_accessory_bom_part：0否，1是。
-- part_identification：1数码印，2素片。
-- status：0停用，1启用。
-- deleted：0有效，1已删除。

CREATE TABLE `process_outsource` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键 ID',
  `outsource_type` tinyint unsigned NOT NULL COMMENT '加工类型',
  `code` varchar(64) NOT NULL COMMENT '外发工序编码',
  `auto_code` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否系统自动编号',
  `name` varchar(100) NOT NULL COMMENT '外发工序名称',
  `factory_type_id` bigint(20) unsigned DEFAULT NULL COMMENT '加工厂分类 ID',
  `send_type` tinyint unsigned NOT NULL COMMENT '交接点',
  `price` decimal(10,4) unsigned DEFAULT NULL COMMENT '工价',
  `business_type` tinyint unsigned DEFAULT NULL COMMENT '业务类型',
  `special_process_type` tinyint unsigned DEFAULT NULL COMMENT '特殊工艺类型',
  `group_ids` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '关联工序组 ID 有序数组',
  `operation_ids` json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '关联工序 ID 有序数组',
  `status` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '启停状态',
  `is_outsource_cut` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否外厂裁剪',
  `is_whole_sew` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否整件缝制',
  `is_whole_outsource` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否整件外发',
  `back_by_second_card` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '按二次发卡回收',
  `is_outsourcing_in` tinyint unsigned NOT NULL DEFAULT 1 COMMENT '是否外协入库',
  `is_scan_in_filter` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否扫码入库时过滤',
  `default_quote` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '默认报价单',
  `default_item_quote` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '默认款号报价单',
  `default_order_quote` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '默认订单报价单',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `active_type_code` varchar(80) GENERATED ALWAYS AS (IF(deleted = 0, CONCAT(outsource_type, ':', code), NULL)) STORED COMMENT '同加工类型有效编码',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除状态',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_active_type_code` (`active_type_code`),
  KEY `idx_type_status` (`deleted`, `outsource_type`, `status`, `create_time` DESC, `id` DESC),
  KEY `idx_factory_type` (`deleted`, `factory_type_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='工序档案模块：外发工序档案';
-- outsource_type：2裁片加工，4外发加工，6面料加工。
-- auto_code：0手工或导入填写，1系统自动生成。
-- send_type：1裁床，2裁片加工，3车缝，4外发加工，5尾部，6面料加工（不含洗水）。
-- business_type：1印花，2绣花，3水洗，4特殊工艺，5生成生产订单，6生成面料生产订单。
-- special_process_type：1印花档案，2绣花档案，3水洗档案，4其他加工档案（仅 business_type = 4 有效）。
-- status：0停用，1启用。
-- is_outsource_cut、is_whole_sew、is_whole_outsource、back_by_second_card、is_outsourcing_in、is_scan_in_filter、default_quote、default_item_quote、default_order_quote：0否，1是。
-- deleted：0有效，1已删除。
