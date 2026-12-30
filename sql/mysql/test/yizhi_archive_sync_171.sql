-- 作者：lzl。只供衣智测试库 192.168.1.243:3308/cy 人工审核，不纳入 DiPlus 自动升级。
-- 先核对备份、原索引和 171 存量，再于停写窗口执行。source_system：DIPLUS 新系统。
CREATE TABLE cy.archive_sync_link (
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
  CONSTRAINT ck_archive_link_scope CHECK (source_system = 'DIPLUS' AND local_scope = '171')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='档案互通对象对照';

CREATE TABLE cy.archive_sync_receipt (
  source_system varchar(8) NOT NULL COMMENT '发送系统',
  source_scope varchar(64) NOT NULL COMMENT '发送企业',
  local_scope varchar(64) NOT NULL COMMENT '接收企业',
  event_key varchar(255) NOT NULL COMMENT '源事务或存量分组标识',
  applied_at datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '成功接收时间',
  PRIMARY KEY (source_system, source_scope, local_scope, event_key),
  CONSTRAINT ck_archive_receipt_scope CHECK (source_system = 'DIPLUS' AND local_scope = '171')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='档案互通接收回执';

-- 非 171 行的表达式为 NULL，保留原查重范围。原编码、企业、名称联合唯一键继续生效。
ALTER TABLE cy.ba_customer
  ADD UNIQUE KEY uk_archive_171 (tenant_id, code, (IF(tenant_id = 171, 1, NULL)));
