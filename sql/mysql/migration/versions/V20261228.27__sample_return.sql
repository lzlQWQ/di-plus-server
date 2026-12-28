-- 样衣借还登记，依赖 V20261225.08。执行前备份，执行后核验唯一索引和记录数。
-- 原已归还单沿用原单状态与归还日期，不伪造历史明细。升级时先停止旧服务归还和借出写入。
-- 归还后已释放部分额度，不可只回退程序。需要回退时须封存增量并对账。
CREATE TABLE sample_return (
    id bigint(20) unsigned NOT NULL COMMENT '归还记录主键',
    document_id bigint(20) unsigned NOT NULL COMMENT '借样单主键',
    document_version int unsigned NOT NULL COMMENT '归还前的借样单版本，同一版本为同批次',
    line_id bigint(20) unsigned NOT NULL COMMENT '原借样明细主键',
    quantity decimal(18,0) unsigned NOT NULL COMMENT '本次归还件数',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '登记人',
    create_time datetime NOT NULL COMMENT '归还登记时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sample_return_batch (document_id, document_version, line_id),
    KEY idx_sample_return_line (line_id, document_id),
    CONSTRAINT ck_sample_return_qty CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='样衣管理·借样明细归还流水';
