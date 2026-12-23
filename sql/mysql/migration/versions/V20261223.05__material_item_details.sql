-- 仅面辅料档案拥有的明细，关联随主档授权及版本控制。
CREATE TABLE `material_item_element` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '面辅料档案 ID',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `level_name` varchar(60) DEFAULT NULL COMMENT '层次',
  `name` varchar(80) DEFAULT NULL COMMENT '成分名称',
  `name_en` varchar(140) DEFAULT NULL COMMENT '英文名称',
  `ratio` decimal(5,2) unsigned NOT NULL COMMENT '占比',
  `remark` varchar(300) DEFAULT NULL COMMENT '备注',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·成分明细';

CREATE TABLE `material_item_attribute` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '面辅料档案 ID',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `name` varchar(80) DEFAULT NULL COMMENT '属性名称',
  `value_text` varchar(500) DEFAULT NULL COMMENT '属性值',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·扩展属性';

CREATE TABLE `material_item_risk` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '面辅料档案 ID',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `risk_type` varchar(80) DEFAULT NULL COMMENT '风险类型',
  `content` varchar(500) DEFAULT NULL COMMENT '风险内容',
  `advice` varchar(500) DEFAULT NULL COMMENT '应对方案',
  `remark` varchar(300) DEFAULT NULL COMMENT '备注',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·风险评估';

CREATE TABLE `material_item_file_note` (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `item_id` bigint(20) unsigned NOT NULL COMMENT '面辅料档案 ID',
  `sort_order` int unsigned NOT NULL COMMENT '显示顺序',
  `file_id` bigint(20) unsigned NOT NULL COMMENT '文件 ID',
  `image_flag` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否图片',
  `name` varchar(160) DEFAULT NULL COMMENT '显示名称',
  `remark` varchar(500) DEFAULT NULL COMMENT '说明',
  `note` varchar(300) DEFAULT NULL COMMENT '标注',
  `portrait` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '竖版',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '版本号',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_order` (item_id,deleted,sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料领域·图档说明';
