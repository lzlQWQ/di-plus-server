-- 采购明细进度。已有采购单及仓储单按采购行查询，不复制汇总量，不改采购状态、库存或授权。
-- 在停写和备份后执行一次。核对表为空、唯一键和状态约束生效，异常时停止升级并按备份恢复。
-- 每次保存五项备注或切换复核状态只追加一条记录。采购行和修订号用于取最新值、防重及回查历史。
-- order_id 用于按采购单批量定位记录，关联关系由业务层在锁定采购单与明细后复核。
CREATE TABLE purchase_progress_event (
    id bigint(20) unsigned NOT NULL COMMENT '采购进度记录主键',
    purchase_id bigint(20) unsigned NOT NULL COMMENT '采购明细主键',
    order_id bigint(20) unsigned NOT NULL COMMENT '采购单主键',
    revision int unsigned NOT NULL COMMENT '采购行进度修订号',
    `action` varchar(16) NOT NULL COMMENT '操作类型',
    reviewed tinyint(1) unsigned NOT NULL COMMENT '操作后是否已复核',
    remark1 varchar(500) NULL COMMENT '未交原因',
    remark2 varchar(500) NULL COMMENT '跟进措施',
    remark3 varchar(500) NULL COMMENT '承诺交期说明',
    remark4 varchar(500) NULL COMMENT '检验备注',
    remark5 varchar(500) NULL COMMENT '其他备注',
    reviewer_id bigint(20) unsigned NULL COMMENT '当前复核人主键',
    review_time datetime NULL COMMENT '当前复核时间',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_purchase_progress_revision (purchase_id,revision),
    KEY idx_purchase_progress_order (order_id),
    CONSTRAINT chk_purchase_progress_revision CHECK (revision>=1),
    CONSTRAINT chk_purchase_progress_review CHECK (
        (`action`='REVIEW' AND reviewed=1 AND reviewer_id IS NOT NULL AND review_time IS NOT NULL)
        OR (`action` IN ('NOTE','UNREVIEW') AND reviewed=0 AND reviewer_id IS NULL AND review_time IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='订单与采购 · 采购明细进度备注及复核历史';
-- action 对应 NOTE 保存备注、REVIEW 复核、UNREVIEW 撤销复核。
-- reviewed 对应 0 未复核、1 已复核。
