-- V20261228.07 外协在外库存、自制入库及默认仓库。前置 V20261228.06。
-- 备份后停写执行。MySQL 8.0.16 及以上，需支持检查约束和函数索引。逐条核对，DDL 不可整批回滚。
-- 库存明细中的款号与物料互斥。合并两个反查索引，按同一表达式检索后仍核对原字段，避免同号误判。
-- 进度索引用于针对报工单汇总已占用量、检查下游引用，非主键索引数仍为五个。
ALTER TABLE stock_line
  ADD COLUMN progress_id bigint(20) unsigned NULL COMMENT '自制成品入库来源报工单' AFTER lot_id,
  ADD CONSTRAINT ck_stock_line_goods CHECK (style_id IS NULL OR material_id IS NULL),
  DROP INDEX idx_stock_style,
  DROP INDEX idx_stock_material,
  ADD KEY idx_stock_goods ((COALESCE(style_id, material_id)), deleted, document_id),
  ADD KEY idx_stock_progress (progress_id, deleted, document_id);
-- stock_document.kind 新增 selfin 自制成品入库单。

-- 历史入库未指定库位，保留 NULL。领料来源追踪继续使用 idx_coop_source_line。
ALTER TABLE cooperation_line
  ADD COLUMN bin_id bigint(20) unsigned NULL COMMENT '入库库位' AFTER stock_id,
  ADD COLUMN loss_quantity decimal(26,8) unsigned NULL COMMENT '核销损耗量' AFTER quantity;
-- cooperation_document.kind 新增 refund 外协退料单、consume 外协用料核销单。

-- 领料的在外增加、冲销仍取原出库流水。此表追加退料与实耗损耗的变化，不再扣减原仓实存。
CREATE TABLE cooperation_outside_event (
  id bigint(20) unsigned NOT NULL COMMENT '在外流水主键',
  document_id bigint(20) unsigned NOT NULL COMMENT '退料或核销单主键',
  line_id bigint(20) unsigned NOT NULL COMMENT '退料或核销明细主键',
  pick_line_id bigint(20) unsigned NOT NULL COMMENT '原领料明细主键',
  version int unsigned NOT NULL COMMENT '本次操作后的单头版本',
  action varchar(16) NOT NULL COMMENT '在外流水动作',
  quantity decimal(26,8) unsigned NOT NULL COMMENT '退回或实际消耗数量',
  loss_quantity decimal(26,8) unsigned NOT NULL COMMENT '损耗数量',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_coop_outside_line_version (line_id, version),
  KEY idx_coop_outside_doc (document_id),
  KEY idx_coop_outside_pick (pick_line_id, create_time, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='外协管理退料及用料核销在外流水';
-- action：post 过账减少在外量、reverse 冲销恢复在外量。

CREATE TABLE basic_warehouse_rule (
  id bigint(20) unsigned NOT NULL COMMENT '主键',
  name varchar(100) NOT NULL COMMENT '规则名称',
  business varchar(32) NOT NULL COMMENT '业务类型',
  department_id bigint(20) unsigned DEFAULT NULL COMMENT '匹配部门，空表示不限',
  category_id bigint(20) unsigned DEFAULT NULL COMMENT '匹配物料分类，空表示不限',
  warehouse_id bigint(20) unsigned NOT NULL COMMENT '默认仓库',
  priority int unsigned NOT NULL DEFAULT 100 COMMENT '优先级，数值越小越优先',
  remark varchar(500) DEFAULT NULL COMMENT '备注',
  disabled_flag tinyint unsigned NOT NULL DEFAULT 0 COMMENT '停用状态',
  version int unsigned NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
  deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标志',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_warehouse_rule_name ((IF(deleted=0, name, NULL))),
  KEY idx_warehouse_rule_match (business, deleted, disabled_flag, priority),
  KEY idx_warehouse_rule_warehouse (warehouse_id, deleted),
  KEY idx_warehouse_rule_department (department_id, deleted),
  KEY idx_warehouse_rule_category (category_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案默认仓库规则';
-- business：receipt 采购收货、fabricpick 外协领面料、accessorypick 外协领辅料、fabricissue 加工领面料、accessoryissue 加工领辅料、buyin 外购入库、processin 外协入库、fabricin 加工面料入库、accessoryin 加工辅料入库、transfer 库存调出、transferin 库存调入、count 库存盘点、adjust 库存调整、otherin 其他入库、otherout 其他出库、sale 成品销售出库、selfin 自制成品入库、roll 面料卷匹登记、safety 安全库存设置。
-- disabled_flag：0 启用、1 停用。deleted：0 有效、1 已删除。
