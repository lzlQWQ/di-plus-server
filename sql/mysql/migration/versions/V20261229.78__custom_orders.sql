-- 订单管理 O03。依赖销售订单 .31 及销售审核 .20。停写并备份，确认三表不存在后按序执行一次。
-- 若部分成功，检查结构与实际写入，恢复备份后再试。禁止重放或覆盖已有业务数据。
CREATE TABLE order_custom (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `number` varchar(32) NOT NULL COMMENT '单号',
  `kind` varchar(16) NOT NULL COMMENT '单据类别',
  `status` varchar(16) NOT NULL COMMENT '状态',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门',
  `customer_id` bigint(20) unsigned NOT NULL COMMENT '客户',
  `due_date` date NOT NULL COMMENT '交货日期',
  `sales_id` bigint(20) unsigned DEFAULT NULL COMMENT '来源销售单',
  `remark` varchar(500) DEFAULT NULL COMMENT '定制要求',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_custom_no (number),
  KEY idx_custom_dept (department_id,deleted,create_time),
  KEY idx_custom_owner (create_by,deleted,create_time),
  KEY idx_custom_sale (sales_id,deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='订单管理·定制单与生产通知';
-- deleted 0 正常，1 已删除。
-- kind CUSTOM 定制，PRODUCTION 生产定制，NOTICE 生产通知。
-- status DRAFT 草稿，SUBMITTED 已提交，APPROVED 已审核，FINANCED 已财审，PRODUCED 已转产，VOID 已作废。
CREATE TABLE order_custom_line (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `order_id` bigint(20) unsigned NOT NULL COMMENT '所属单据',
  `seq` int unsigned NOT NULL COMMENT '行序',
  `sku_id` bigint(20) unsigned NOT NULL COMMENT '货品规格',
  `quantity` decimal(24,8) unsigned NOT NULL COMMENT '件数',
  `sales_id` bigint(20) unsigned DEFAULT NULL COMMENT '来源销售单',
  `sales_line_id` bigint(20) unsigned DEFAULT NULL COMMENT '销售明细',
  `reserved` tinyint unsigned NOT NULL COMMENT '占用销售行标记',
  `production_id` bigint(20) unsigned DEFAULT NULL COMMENT '当前生成的生产单',
  `line_remark` varchar(500) DEFAULT NULL COMMENT '明细说明',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_custom_parent (order_id,deleted,seq),
  KEY idx_custom_reserved (sales_id,reserved,deleted,sales_line_id),
  UNIQUE KEY uk_custom_sale_line ((IF(reserved = 1 AND deleted = 0, sales_line_id, NULL))),
  CONSTRAINT chk_custom_qty CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='订单管理·定制与通知明细';
-- deleted 0 正常，1 已删除。
-- reserved 0 未占用，1 占用。
CREATE TABLE sales_order_sub_item (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `sales_id` bigint(20) unsigned NOT NULL COMMENT '销售订单',
  `sales_line_id` bigint(20) unsigned NOT NULL COMMENT '销售明细',
  `parent_sku_id` bigint(20) unsigned NOT NULL COMMENT '套装规格',
  `part_id` bigint(20) unsigned NOT NULL COMMENT '组成行',
  `sku_id` bigint(20) unsigned NOT NULL COMMENT '子款规格',
  `quantity` decimal(36,8) unsigned NOT NULL COMMENT '换算件数',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
  `create_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_sales_sub_order (sales_id,deleted,sales_line_id),
  UNIQUE KEY uk_sales_sub_line (sales_line_id,part_id,(IF(deleted = 0, 1, NULL)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='订单管理·销售订单子款明细';
-- deleted 0 正常，1 已删除。
