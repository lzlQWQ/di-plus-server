-- 订单管理，销售订单与店铺配货额度。适用 V20261228.30，须先停写备份并确认两表不存在。
-- 按顺序执行，不可重放。DDL 中断时检查建表结果，恢复原备份后再试。已有业务数据不得直接删表。
CREATE TABLE sales_order (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `number` varchar(32) NOT NULL COMMENT '单号',
  `status` varchar(16) NOT NULL COMMENT '状态',
  `department_id` bigint(20) unsigned NOT NULL COMMENT '建档部门',
  `biz_date` date NOT NULL COMMENT '开单日期',
  `customer_id` bigint(20) unsigned NOT NULL COMMENT '客户',
  `shop` varchar(120) DEFAULT NULL COMMENT '店铺',
  `due_date` date NOT NULL COMMENT '交货日期',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `total_quantity` decimal(36,8) unsigned NOT NULL COMMENT '合计数量',
  `total_amount` decimal(36,10) unsigned NOT NULL COMMENT '合计金额',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_so_number (number),
  KEY idx_so_customer (customer_id,status,deleted),
  KEY idx_so_dept (department_id,deleted,biz_date),
  KEY idx_so_owner (create_by,deleted,biz_date),
  CONSTRAINT chk_so_status CHECK (status IN ('DRAFT','APPROVED','CLOSED','VOID'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='订单管理·销售订单';
-- status DRAFT 草稿，APPROVED 已审核，CLOSED 已关闭余量，VOID 已作废。
-- deleted 0 正常，1 已删除。
CREATE TABLE sales_order_line (
  `id` bigint(20) unsigned NOT NULL COMMENT '主键',
  `order_id` bigint(20) unsigned NOT NULL COMMENT '销售订单',
  `seq` int unsigned NOT NULL COMMENT '行序',
  `sku_id` bigint(20) unsigned NOT NULL COMMENT '款色码规格',
  `po` varchar(100) DEFAULT NULL COMMENT 'PO',
  `quantity` decimal(24,8) unsigned NOT NULL COMMENT '订单数量',
  `price` decimal(24,8) unsigned NOT NULL COMMENT '销售单价',
  `amount` decimal(36,10) unsigned NOT NULL COMMENT '明细金额',
  `line_remark` varchar(500) DEFAULT NULL COMMENT '明细备注',
  `version` int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `deleted` tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
  `create_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `update_by` bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_so_line_order (order_id,deleted,seq),
  KEY idx_so_line_sku (sku_id,deleted,order_id),
  CONSTRAINT chk_so_line_qty CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='订单管理·销售订单明细';
-- deleted 0 正常，1 已删除。
