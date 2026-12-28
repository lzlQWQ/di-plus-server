-- 仅追加已审加工单的调整申请，首次执行前备份。原单、领料、入库、结算与预付款均不回填。
CREATE TABLE cooperation_adjustment (
  id bigint(20) unsigned NOT NULL COMMENT '申请主键',
  document_id bigint(20) unsigned NOT NULL COMMENT '加工单主键',
  document_version int unsigned NOT NULL COMMENT '提交后加工单版本',
  status varchar(16) NOT NULL COMMENT '申请状态',
  reason varchar(300) NOT NULL COMMENT '调整原因',
  adjustment_data json NOT NULL COMMENT '调整前后数价及工序合同分期明细',
  version int unsigned NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
  create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
  create_time datetime NOT NULL COMMENT '创建时间',
  update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
  update_time datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_coop_adjustment_revision (document_id, document_version),
  KEY idx_coop_adjustment_status (document_id, status, document_version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='外协与物料加工调整申请';
-- status：PENDING 待审核、APPROVED 已审核、REJECTED 已驳回。原单锁内提交、审核或驳回，不删除历史。
-- adjustment_data：数价以十进制字符串固化，避免经过数据库 JSON 浮点转换。合同、分期及工序拆价保留完整内容，原单数价仅保存变动行。
