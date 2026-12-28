-- V20261228.04 库存单据。依赖 V20261228.03，执行前停写并备份，DDL 部分成功时不得重放。
-- 调整数量及合计支持调减，盘点差异支持盘亏，三者保留符号。数量精度与 supply_event.delta 一致。
CREATE TABLE stock_document (
  id bigint(20) unsigned NOT NULL COMMENT '主键',
  number varchar(32) NOT NULL COMMENT '库存单号',
  kind varchar(32) NOT NULL COMMENT '单据类别',
  status varchar(32) NOT NULL COMMENT '单据状态',
  department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
  biz_date date NOT NULL COMMENT '业务日期',
  warehouse_id bigint(20) unsigned NOT NULL COMMENT '业务仓库或调出仓库',
  target_warehouse_id bigint(20) unsigned NULL COMMENT '调入仓库',
  customer_id bigint(20) unsigned NULL COMMENT '销售出库客户',
  reason varchar(500) NULL COMMENT '业务原因',
  remark varchar(500) NULL COMMENT '单据备注',
  total_quantity decimal(36,10) NULL COMMENT '合计数量，调整单允许负数',
  total_amount decimal(36,10) unsigned NULL COMMENT '合计金额',
  version int unsigned NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
  deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标志',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_stock_number (number),
  KEY idx_stock_page (kind, deleted, status, create_time),
  KEY idx_stock_warehouse (warehouse_id, kind, deleted, status),
  KEY idx_stock_target (target_warehouse_id, deleted, status),
  KEY idx_stock_customer (customer_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='库存单据';
-- kind：transfer 库存调拨单、count 库存盘点单、adjust 库存调整单、otherin 其他入库单、otherout 其他出库单、sale 成品销售出库单、roll 面料卷匹登记、safety 安全库存设置。
-- status：DRAFT 草稿、APPROVED 已审、POSTED 已过账、VOID 已作废。
-- deleted：0 有效、1 已删除。

CREATE TABLE stock_line (
  id bigint(20) unsigned NOT NULL COMMENT '明细主键，生成批次时兼作新批次主键',
  document_id bigint(20) unsigned NOT NULL COMMENT '所属库存单据',
  biz_seq int unsigned NOT NULL COMMENT '单内行序',
  lot_id bigint(20) unsigned NULL COMMENT '来源库存批次',
  material_id bigint(20) unsigned NULL COMMENT '面辅料',
  style_id bigint(20) unsigned NULL COMMENT '成品款号',
  bin_id bigint(20) unsigned NULL COMMENT '业务货位或调出货位',
  target_bin_id bigint(20) unsigned NULL COMMENT '调入货位',
  po varchar(255) NULL COMMENT '订单PO',
  color varchar(255) NULL COMMENT '颜色',
  biz_size varchar(255) NULL COMMENT '成品尺码',
  spec varchar(255) NULL COMMENT '物料规格',
  batch varchar(200) NULL COMMENT '新入库批号',
  barcode varchar(200) NULL COMMENT '卷匹条码，历史保留不复用',
  unit varchar(200) NULL COMMENT '库存单位',
  quantity decimal(36,10) NOT NULL COMMENT '业务数量、盘点实盘数或安全库存下限，调整单允许负数',
  price decimal(36,10) unsigned NULL COMMENT '本行单价',
  amount decimal(36,10) unsigned NULL COMMENT '本行金额',
  book_quantity decimal(36,10) unsigned NULL COMMENT '盘点账面数量',
  difference decimal(36,10) NULL COMMENT '实盘减账面，盘亏为负数',
  upper_quantity decimal(36,10) unsigned NULL COMMENT '安全库存上限',
  event_mark bigint(20) unsigned NULL COMMENT '盘点基准的最后一条库存流水主键',
  line_remark varchar(500) NULL COMMENT '明细备注',
  version int unsigned NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
  deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标志',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_stock_barcode (barcode),
  KEY idx_stock_lines (document_id, deleted, biz_seq),
  KEY idx_stock_lot (lot_id, deleted, document_id),
  KEY idx_stock_material (material_id, deleted, document_id),
  KEY idx_stock_style (style_id, deleted, document_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='库存明细';
-- deleted：0 有效、1 已删除。

-- 调拨与卷匹一行一版本有出、入两条事件。入库侧及其冲销同属一组；出库侧与原有业务沿用同一防重组。
ALTER TABLE supply_event
  DROP INDEX uk_supply_event,
  ADD UNIQUE KEY uk_supply_event (record_id, record_version, (CASE WHEN action_name IN ('stock-in','stock-revin') THEN 1 ELSE 0 END));
