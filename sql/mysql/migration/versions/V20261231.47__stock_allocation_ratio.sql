-- V20261231.47 配货箱规配比。在 .46 核对完成后，停写、备份并运行 配货配比_核对.sql 的 A、B 两节。
-- 一条 CREATE 隐式提交；结果不明时先查结构和约束，不重跑。仅对今后显式保存的配货记录分组，不改存量单据。
CREATE TABLE stock_allocation_ratio (
    id bigint(20) unsigned NOT NULL COMMENT '配货配比行主键',
    document_id bigint(20) unsigned NOT NULL COMMENT '配货单主键',
    document_version int unsigned NOT NULL COMMENT '保存配比后的配货单版本',
    source_line_id bigint(20) unsigned NOT NULL COMMENT '配货原行主键',
    source_line_version int unsigned NOT NULL COMMENT '配货原行版本',
    group_no int unsigned NOT NULL COMMENT '配比组序号',
    box_count int unsigned NOT NULL COMMENT '本组相同箱数',
    units_per_box int unsigned NOT NULL COMMENT '本组每箱的该原行件数',
    tail tinyint unsigned NOT NULL DEFAULT 0 COMMENT '是否尾包',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标记',
    active_source_line_id bigint(20) unsigned GENERATED ALWAYS AS (IF(deleted=0,source_line_id,NULL)) STORED COMMENT '组内有效配货行主键',
    PRIMARY KEY (id),
    UNIQUE KEY uk_stock_ratio_line (document_id,group_no,active_source_line_id),
    CONSTRAINT ck_stock_ratio_source CHECK (document_id>0 AND source_line_id>0 AND document_version>0),
    CONSTRAINT ck_stock_ratio_package CHECK (group_no BETWEEN 1 AND 100 AND box_count BETWEEN 1 AND 100
        AND units_per_box BETWEEN 1 AND 2147483647 AND (tail=0 OR (tail=1 AND box_count=1))),
    CONSTRAINT ck_stock_ratio_deleted CHECK (deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='库存 配货按原行分组的箱规配比';
-- tail 0 常规箱、1 尾包。deleted 0 有效、1 历史。
