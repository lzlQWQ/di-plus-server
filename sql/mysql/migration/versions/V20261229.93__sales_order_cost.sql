-- 依赖 V20261229.20。停写备份后确认 sales_order_cost 不存在，再执行一次。中断时恢复备份。
-- 成本表不修改历史销售金额；未录成本不生成利润。物料主键为空表示普通费用。
CREATE TABLE sales_order_cost (
  id bigint(20) unsigned NOT NULL COMMENT '主键',
  order_id bigint(20) unsigned NOT NULL COMMENT '销售订单',
  seq int unsigned NOT NULL COMMENT '行序',
  cost_material_id bigint(20) unsigned DEFAULT NULL COMMENT '物料',
  cost_item varchar(120) NOT NULL COMMENT '费用项目或用料部位',
  cost_quantity decimal(24,8) unsigned NOT NULL COMMENT '用量或数量',
  cost_price decimal(24,8) unsigned NOT NULL COMMENT '成本单价',
  cost_amount decimal(36,10) unsigned NOT NULL COMMENT '成本金额',
  cost_remark varchar(500) DEFAULT NULL COMMENT '费用备注',
  version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标志',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_sales_cost_order (order_id, deleted, seq),
  KEY idx_sales_cost_material (cost_material_id, deleted),
  CONSTRAINT chk_sales_cost_qty CHECK (cost_quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='销售订单物料与费用';
-- deleted 0 正常，1 已删除。
