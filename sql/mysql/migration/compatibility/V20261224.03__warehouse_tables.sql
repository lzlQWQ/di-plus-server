-- 仓库档案 · 表结构与固定根（前置版本 20261224.02）
-- 作者：lzl
-- 执行前暂停写入并核实备份。DDL 隐式提交，本文件只执行一次。

CREATE TABLE basic_warehouse (
  id BIGINT(20) UNSIGNED NOT NULL COMMENT '主键',
  parent_id BIGINT(20) UNSIGNED DEFAULT NULL COMMENT '上级仓库 ID，仅根节点为空',
  sort_order INT UNSIGNED NOT NULL COMMENT '同级顺序',
  code VARCHAR(255) NOT NULL COMMENT '仓库编码',
  auto_code TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否系统自动编码',
  name VARCHAR(160) NOT NULL COMMENT '仓库名称',
  customer_id BIGINT(20) UNSIGNED DEFAULT NULL COMMENT '关联客户 ID',
  company_id BIGINT(20) UNSIGNED DEFAULT NULL COMMENT '所属公司 ID',
  department_id BIGINT(20) UNSIGNED DEFAULT NULL COMMENT '所属部门 ID',
  type TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '类型',
  warehouse_type TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '仓库类型',
  produce_unit VARCHAR(50) DEFAULT NULL COMMENT '生产单位，取 partner_produce_unit 字典显示文字',
  floor VARCHAR(5) DEFAULT NULL COMMENT '楼层',
  heavy_goods_max_layer_no INT UNSIGNED DEFAULT NULL COMMENT '重货最大存储层号',
  jst_warehouse_main_code VARCHAR(20) DEFAULT NULL COMMENT '聚水潭主仓编号',
  jst_warehouse_code VARCHAR(50) DEFAULT NULL COMMENT '聚水潭分仓编号',
  oracle_ns_erp_id VARCHAR(50) DEFAULT NULL COMMENT 'oracleNs 仓库 ID',
  remark VARCHAR(255) DEFAULT NULL COMMENT '备注',
  warehouse_in_id BIGINT(20) UNSIGNED DEFAULT NULL COMMENT '调入仓库 ID',
  location_in_id BIGINT(20) UNSIGNED DEFAULT NULL COMMENT '调入库位 ID',
  enabled TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '启用',
  ims_distinguish_stock TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '区分库位',
  is_add_stock TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '增加库存',
  card_again_in TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '允许多次入库',
  is_negative TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '负库存',
  including_tax TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '含税',
  aps_order TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '生产订单',
  order_mate_close TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '订单物料结案',
  ims_in_out_count TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '参与成品出入库计算',
  is_transit TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '中转仓',
  is_auto_allot TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '参与自动调拨运算',
  ims_order_close TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '销售订单结案仓库',
  ims_stock_diff_order TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '成品库存区分生产订单',
  gen_bill_default_price TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '有单价金额',
  is_extract_stock TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '抽库存仓',
  not_reserve_stock TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '不库存预留',
  is_dict TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '库位手输建档',
  empty_box_unbind_location TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '空箱解绑库位',
  active_code VARCHAR(255) GENERATED ALWAYS AS (IF(deleted = 0, code, NULL)) STORED COMMENT '有效仓库编码',
  active_name VARCHAR(160) GENERATED ALWAYS AS (IF(deleted = 0, name, NULL)) STORED COMMENT '有效仓库名称',
  active_root TINYINT UNSIGNED GENERATED ALWAYS AS (IF(deleted = 0 AND parent_id IS NULL, 1, NULL)) STORED COMMENT '有效根节点标记',
  version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '删除状态',
  create_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_active_code (active_code),
  UNIQUE KEY uk_active_name (active_name),
  UNIQUE KEY uk_active_root (active_root),
  KEY idx_parent_order (parent_id, deleted, sort_order, id),
  KEY idx_customer (customer_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案模块：仓库树与仓库资料';
-- type：1成品仓、2面料仓、3半成品仓、4裁片仓、5辅料仓、6包装材料、7面辅料仓、8样衣仓、9通用仓、
-- 10面料余料仓、11辅料余料仓、12成品面料仓、13胚布仓、14纱线仓、15板面料仓、16板辅料仓、17板面辅料仓、
-- 18面料线边仓、19辅料线边仓、20工作站、21接驳仓。
-- warehouse_type：1正品仓、2B品仓、3次品仓、4配件仓、5退货仓。
-- enabled：0停用、1启用。auto_code 及其余业务开关：0否、1是。deleted：0正常、1已删除。

CREATE TABLE basic_location (
  id BIGINT(20) UNSIGNED NOT NULL COMMENT '主键',
  warehouse_id BIGINT(20) UNSIGNED NOT NULL COMMENT '所属仓库 ID',
  code VARCHAR(50) NOT NULL COMMENT '库位编码',
  auto_code TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否系统自动编码',
  name VARCHAR(100) NOT NULL COMMENT '库位名称',
  natural_code_key VARCHAR(1300) NOT NULL COMMENT '库位编码自然排序键',
  enabled TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '启用',
  is_empty_box TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否空箱',
  replenish_empty_box TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否补空箱',
  box_back_to_warehouse TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '料箱回库',
  capacity_qty INT UNSIGNED DEFAULT NULL COMMENT '容量',
  shelf_no INT UNSIGNED DEFAULT NULL COMMENT '货架号',
  layer_no INT UNSIGNED DEFAULT NULL COMMENT '层号',
  layer_height INT UNSIGNED DEFAULT NULL COMMENT '层高',
  version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '删除状态',
  create_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_active_code ((IF(deleted = 0, code, NULL))),
  KEY idx_warehouse_enabled_code (warehouse_id, deleted, enabled, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案模块：仓库直属库位';
-- enabled：0停用、1启用。auto_code、is_empty_box、replenish_empty_box、box_back_to_warehouse：0否、1是。deleted：0正常、1已删除。

CREATE TABLE basic_location_customer (
  id BIGINT(20) UNSIGNED NOT NULL COMMENT '主键',
  location_id BIGINT(20) UNSIGNED NOT NULL COMMENT '库位 ID',
  customer_id BIGINT(20) UNSIGNED NOT NULL COMMENT '客户 ID',
  version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '删除状态',
  create_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_location_customer (location_id, customer_id, (IF(deleted = 0, 1, NULL))),
  KEY idx_customer (customer_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案模块：库位关联客户';
-- deleted：0正常、1已删除。

CREATE TABLE basic_location_accessory (
  id BIGINT(20) UNSIGNED NOT NULL COMMENT '主键',
  location_id BIGINT(20) UNSIGNED NOT NULL COMMENT '库位 ID',
  item_id BIGINT(20) UNSIGNED NOT NULL COMMENT '辅料 ID',
  version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '删除状态',
  create_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_location_item (location_id, item_id, (IF(deleted = 0, 1, NULL))),
  KEY idx_item (item_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案模块：库位关联辅料';
-- deleted：0正常、1已删除。

CREATE TABLE material_item_location (
  id BIGINT(20) UNSIGNED NOT NULL COMMENT '主键',
  item_id BIGINT(20) UNSIGNED NOT NULL COMMENT '物料 ID',
  spec_name VARCHAR(100) NOT NULL COMMENT '规格名称，无规格时填空串',
  color_code VARCHAR(100) NOT NULL COMMENT '色号，无颜色时填空串',
  location_id BIGINT(20) UNSIGNED NOT NULL COMMENT '货位对应的库位 ID',
  version INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '删除状态',
  create_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_by BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time DATETIME DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_item_spec_color (item_id, spec_name, color_code, (IF(deleted = 0, 1, NULL))),
  KEY idx_location (location_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料模块：面辅料按规格和色号指定的货位';
-- deleted：0正常、1已删除。

ALTER TABLE customer_archive ADD INDEX idx_warehouse (warehouse_id, deleted);
ALTER TABLE role_data_scope
  ADD COLUMN warehouse_ids JSON DEFAULT NULL COMMENT '指定仓库 ID 列表' AFTER department_ids;
ALTER TABLE user_direct_permission
  ADD COLUMN warehouse_ids JSON DEFAULT NULL COMMENT '指定仓库 ID 列表' AFTER department_ids;

SET @basic_warehouse_id = (SELECT COALESCE(MAX(id), 0) FROM basic_warehouse);
SET @basic_warehouse_id = @basic_warehouse_id + 1;
INSERT INTO basic_warehouse (id, parent_id, sort_order, code, name)
VALUES (@basic_warehouse_id, NULL, 0, 'Warehouse', '仓库');
