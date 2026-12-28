-- V20261228.01 外协单据。基于 V20261225.11，首次安装或升级前先备份。
-- 仅创建两张业务表，不改写旧业务、菜单及授权。中断后先核对已建表，禁止重复执行。
CREATE TABLE cooperation_document (
  id bigint(20) unsigned NOT NULL COMMENT '主键',
  number varchar(32) NOT NULL COMMENT '外协单号',
  kind varchar(32) NOT NULL COMMENT '单据类别',
  status varchar(32) NOT NULL COMMENT '单据状态',
  department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
  biz_date date NOT NULL COMMENT '业务日期',
  due_date date NULL COMMENT '交货日期',
  source_id bigint(20) unsigned NULL COMMENT '来源单据',
  supplier_id bigint(20) unsigned NULL COMMENT '供应商',
  factory_id bigint(20) unsigned NULL COMMENT '加工厂',
  process_id bigint(20) unsigned NULL COMMENT '外发工序',
  production_id bigint(20) unsigned NULL COMMENT '生产订单',
  employee_id bigint(20) unsigned NULL COMMENT '跟单员',
  contract_id bigint(20) unsigned NULL COMMENT '合同条款',
  warehouse_id bigint(20) unsigned NULL COMMENT '出入库仓库',
  extra_fee decimal(26,8) unsigned NULL COMMENT '其他费用',
  total_quantity decimal(26,8) unsigned NULL COMMENT '产出行合计数量',
  total_amount decimal(26,8) unsigned NULL COMMENT '单据合计金额',
  remark varchar(500) NULL COMMENT '单据备注',
  version int unsigned NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
  deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标志',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_coop_number (number),
  KEY idx_coop_page (kind, deleted, status, create_time),
  KEY idx_coop_source (source_id, deleted, kind, status),
  KEY idx_coop_production (production_id, deleted),
  KEY idx_coop_factory (factory_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='外协单据';
-- kind：buy 成品外购单、buyin 外购入库单、buyreturn 外购退货单、process 外协加工单、fabricpick 外协领面料单、accessorypick 外协领辅料单、processin 外协入库单、processreturn 外协退货单、settle 外协结算单、material 物料加工单、fabricissue 加工领面料单、accessoryissue 加工领辅料单、fabricin 加工面料入库单、accessoryin 加工辅料入库单。
-- status：DRAFT 草稿、APPROVED 已审、POSTED 已过账、VOID 已作废。
-- deleted：0 有效、1 已删除。

CREATE TABLE cooperation_line (
  id bigint(20) unsigned NOT NULL COMMENT '明细主键',
  document_id bigint(20) unsigned NOT NULL COMMENT '所属外协单据',
  biz_seq int unsigned NOT NULL COMMENT '单内行序',
  line_type varchar(32) NOT NULL COMMENT '产出或用料类别',
  source_line_id bigint(20) unsigned NULL COMMENT '直接来源行',
  production_line_id bigint(20) unsigned NULL COMMENT '生产订单行',
  style_id bigint(20) unsigned NULL COMMENT '成品款号',
  po varchar(255) NULL COMMENT '订单PO',
  color varchar(255) NULL COMMENT '成品颜色',
  biz_size varchar(255) NULL COMMENT '成品尺码',
  material_id bigint(20) unsigned NULL COMMENT '面辅料',
  spec varchar(255) NULL COMMENT '物料规格',
  stock_id bigint(20) unsigned NULL COMMENT '领料库存批次',
  quantity decimal(26,8) unsigned NOT NULL COMMENT '本行数量',
  price decimal(26,8) unsigned NULL COMMENT '本行单价',
  amount decimal(26,8) unsigned NULL COMMENT '本行金额',
  line_remark varchar(500) NULL COMMENT '明细备注',
  version int unsigned NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
  deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标志',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_coop_lines (document_id, deleted, biz_seq),
  KEY idx_coop_source_line (source_line_id, deleted, document_id),
  KEY idx_coop_production_line (production_line_id, deleted, document_id),
  KEY idx_coop_stock (stock_id, deleted),
  KEY idx_coop_material (material_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='外协单据明细';
-- line_type：OUTPUT 产出或本次出入库行、BOM 加工耗用行。
-- deleted：0 有效、1 已删除。
