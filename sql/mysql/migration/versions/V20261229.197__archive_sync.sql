-- 作者：lzl。按 sql/mysql/README.md 核对结构、存量与恢复点。
-- 生成列与客户编码同步扩容，沿用有效编码唯一索引及原删除条件。
ALTER TABLE customer_archive
  MODIFY COLUMN code varchar(255) NOT NULL COMMENT '客户编码',
  MODIFY COLUMN active_code varchar(255) GENERATED ALWAYS AS (IF(deleted = 0, code, NULL)) STORED COMMENT '有效编码';

-- source_system：YIZHI 衣智。接收企业由应用核对。
CREATE TABLE archive_sync_link (
  id bigint(20) unsigned NOT NULL COMMENT '对照主键',
  source_system varchar(8) NOT NULL COMMENT '建档系统',
  source_scope varchar(64) NOT NULL COMMENT '建档企业',
  local_scope varchar(64) NOT NULL COMMENT '接收企业',
  kind varchar(64) NOT NULL COMMENT '档案种类或明细角色',
  source_key varchar(255) NOT NULL COMMENT '建档端稳定标识',
  local_key varchar(255) NOT NULL COMMENT '接收端稳定标识',
  PRIMARY KEY (id),
  UNIQUE KEY uk_source (source_system, source_scope, kind, source_key, local_scope),
  UNIQUE KEY uk_local (local_scope, kind, local_key),
  CONSTRAINT ck_archive_link_scope CHECK (source_system = 'YIZHI' AND source_scope = '171')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='档案互通对象对照';

CREATE TABLE archive_sync_receipt (
  source_system varchar(8) NOT NULL COMMENT '发送系统',
  source_scope varchar(64) NOT NULL COMMENT '发送企业',
  local_scope varchar(64) NOT NULL COMMENT '接收企业',
  event_key varchar(255) NOT NULL COMMENT '源事务或存量分组标识',
  applied_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '成功接收时间',
  PRIMARY KEY (source_system, source_scope, local_scope, event_key),
  CONSTRAINT ck_archive_receipt_scope CHECK (source_system = 'YIZHI' AND source_scope = '171')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='档案互通接收回执';

-- action：MERGE 合并。args 中 fromIds 为去重的来源集合，toId 为集合外的保留方。
CREATE TABLE archive_sync_action (
  id bigint(20) unsigned NOT NULL COMMENT '操作主键',
  scope varchar(64) NOT NULL COMMENT '发起企业',
  kind varchar(64) NOT NULL COMMENT '档案种类',
  action varchar(32) NOT NULL COMMENT '业务动作',
  args json NOT NULL COMMENT '操作涉及的对象标识',
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='档案互通多行操作';
