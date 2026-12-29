-- B11 基础档案。仅新建托盘主表、当前装盘关系，不改库存与原仓库、库位、装箱档案。
-- 两表须均不存在。DDL 独立提交，部分成功时先核对结构，禁止覆盖已有档案。
CREATE TABLE basic_pallet (
  id bigint(20) unsigned NOT NULL COMMENT '托盘主键',
  code varchar(50) NOT NULL COMMENT '托盘编码',
  auto_code tinyint unsigned NOT NULL COMMENT '是否系统发号',
  name varchar(100) NOT NULL COMMENT '托盘名称',
  department_id bigint(20) unsigned DEFAULT NULL COMMENT '建档部门',
  warehouse_id bigint(20) unsigned DEFAULT NULL COMMENT '绑定仓库',
  location_id bigint(20) unsigned DEFAULT NULL COMMENT '绑定库位',
  box_count int unsigned NOT NULL DEFAULT 0 COMMENT '在盘箱数',
  quantity int unsigned NOT NULL DEFAULT 0 COMMENT '在盘件数',
  remark varchar(500) DEFAULT NULL COMMENT '托盘备注',
  deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记',
  version int unsigned NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_basic_pallet_code ((IF(deleted=0, code, NULL))),
  UNIQUE KEY uk_basic_pallet_location ((IF(deleted=0, location_id, NULL))),
  KEY idx_basic_pallet_warehouse (warehouse_id,deleted),
  KEY idx_basic_pallet_department (department_id,deleted),
  KEY idx_basic_pallet_owner (create_by,deleted),
  CONSTRAINT ck_basic_pallet_location CHECK (location_id IS NULL OR warehouse_id IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案托盘及当前仓位';

CREATE TABLE basic_pallet_line (
  id bigint(20) unsigned NOT NULL COMMENT '装盘关系主键',
  pallet_id bigint(20) unsigned NOT NULL COMMENT '托盘主键',
  box_id bigint(20) unsigned NOT NULL COMMENT '装箱箱贴主键',
  box_code varchar(100) NOT NULL COMMENT '已封箱箱码',
  quantity int unsigned NOT NULL COMMENT '封箱件数',
  version int unsigned NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
  create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_basic_pallet_line_box (box_id),
  KEY idx_basic_pallet_line_parent (pallet_id,create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='基础档案托盘当前装箱明细';
