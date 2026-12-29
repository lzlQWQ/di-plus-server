CREATE TABLE stock_packing (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `number` varchar(40) NOT NULL COMMENT '计划单号',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门',
  `kind` varchar(20) NOT NULL COMMENT '库存单类型',
  `document_id` bigint(20) unsigned NOT NULL COMMENT '库存来源单',
  `document_number` varchar(40) NOT NULL COMMENT '来源单号',
  `capacity` int unsigned NOT NULL COMMENT '每箱上限件数',
  `quantity` int unsigned NOT NULL COMMENT '计划件数',
  `mark` varchar(200) DEFAULT NULL COMMENT '唛头',
  `status` varchar(16) NOT NULL COMMENT '装箱状态',
  `active_source` bigint(20) unsigned AS (CASE WHEN status <> 'CANCELLED' THEN document_id END) STORED COMMENT '有效来源键',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_stock_packing_number (number),
  UNIQUE KEY uk_stock_packing_source (active_source),
  KEY idx_stock_packing_doc (document_id,status),
  KEY idx_stock_packing_scope (department_id,create_time),
  KEY idx_stock_packing_owner (create_by,create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='成品管理 · 成品装箱计划';
-- kind 自制入库 selfin、成品其他入库 otherin、销售出库 sale；status DRAFT 装箱中、HELD 挂起、POSTED 已过账、CANCELLED 撤销

CREATE TABLE stock_packing_box (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `plan_id` bigint(20) unsigned NOT NULL COMMENT '装箱计划',
  `box_code` varchar(40) NOT NULL COMMENT '箱贴条码',
  `box_status` varchar(16) NOT NULL COMMENT '封箱状态',
  `weight` decimal(12,3) unsigned DEFAULT NULL COMMENT '实称毛重公斤',
  `open_count` int unsigned NOT NULL DEFAULT 0 COMMENT '已开箱次数',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_packing_box_code (box_code),
  KEY idx_packing_box_plan (plan_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='成品管理 · 成品箱贴';
-- box_status OPEN 待装、SEALED 已封、CHECKED 已稽查

CREATE TABLE stock_packing_piece (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `plan_id` bigint(20) unsigned NOT NULL COMMENT '装箱计划',
  `box_id` bigint(20) unsigned NOT NULL COMMENT '当前所属箱贴',
  `line_id` bigint(20) unsigned NOT NULL COMMENT '来源库存行',
  `piece_code` varchar(40) NOT NULL COMMENT '商品单件唯一码',
  `packed` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '已扫码装箱',
  `stopped` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '单件码停用',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_packing_piece_code (piece_code),
  KEY idx_packing_piece_plan (plan_id,box_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='成品管理 · 成品单件码';
-- packed、stopped 0 否、1 是
