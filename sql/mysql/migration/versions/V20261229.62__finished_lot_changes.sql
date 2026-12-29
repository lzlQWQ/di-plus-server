-- V20261229.62 依赖库存单据和共用批次视图。停写备份后执行一次，重复建表将失败。
-- 逐批追加，非覆盖式更新。合并只引用调整单，实存由原调整单过账及冲销维护。
CREATE TABLE stock_finished_change (
    id bigint(20) unsigned NOT NULL COMMENT '改批或合并记录主键',
    lot_id bigint(20) unsigned NOT NULL COMMENT '成品原批次行主键',
    revision bigint(20) unsigned NOT NULL COMMENT '同批次从一递增的操作版本',
    old_batch varchar(200) NOT NULL COMMENT '操作前批号',
    new_batch varchar(200) NOT NULL COMMENT '现用批号，合并保留原值',
    document_id bigint(20) unsigned NULL COMMENT '合并调整单主键，改批为空',
    target_lot_id bigint(20) unsigned NULL COMMENT '合并保留批次主键，改批为空',
    event_mark bigint(20) unsigned NOT NULL COMMENT '操作前非零流水条数',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_stock_finished_revision (lot_id, revision),
    UNIQUE KEY uk_stock_finished_merge (document_id, lot_id),
    CONSTRAINT chk_stock_finished_merge CHECK ((document_id IS NULL AND target_lot_id IS NULL AND old_batch <> new_batch)
        OR (document_id IS NOT NULL AND target_lot_id IS NOT NULL AND old_batch = new_batch))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='库存管理：成品改批与合并追溯，不允许编辑或删除';
