-- 主线 V20261231.20，依赖 V20261231.19。先按 sql/mysql/README.md 暂停写入、备份并核对三张表不存在。
-- 空库逐版安装和存量升级共用本文件。DDL 隐式提交，执行中断后先核对现场，禁止重放。
-- 不按批次、航次或同名港口推断旧费用的进口主单。历史费用和原入库单完全保留。
CREATE TABLE finance_import_bill (
    id bigint(20) unsigned NOT NULL COMMENT '进口单主键',
    department_id bigint(20) unsigned NOT NULL COMMENT '建档部门',
    number varchar(64) NOT NULL COMMENT '进口单号',
    status varchar(16) NOT NULL COMMENT '单据状态',
    bill_date date NOT NULL COMMENT '填单日期',
    voyage varchar(100) NOT NULL COMMENT '船名航次或航班',
    departure_port_id bigint(20) unsigned NOT NULL COMMENT '起运港档案',
    arrival_port_id bigint(20) unsigned NOT NULL COMMENT '到达港档案',
    etd date DEFAULT NULL COMMENT '预计离港',
    eta date DEFAULT NULL COMMENT '预计抵港',
    customs_number varchar(100) DEFAULT NULL COMMENT '报关单号',
    declaration_date date DEFAULT NULL COMMENT '报关日期',
    remark varchar(500) DEFAULT NULL COMMENT '备注',
    declarations json NOT NULL COMMENT '入库来源、报关信息和分箱明细',
    approved_time datetime DEFAULT NULL COMMENT '当前有效审核时间',
    version int unsigned NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    deleted tinyint unsigned NOT NULL DEFAULT 0 COMMENT '删除标志',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_import_bill_number (number),
    KEY idx_import_bill_departure (departure_port_id, deleted, status),
    KEY idx_import_bill_arrival (arrival_port_id, deleted, status),
    KEY idx_import_bill_department (department_id, deleted, create_time, id),
    KEY idx_import_bill_creator (create_by, deleted, create_time, id),
    CONSTRAINT chk_import_bill_status CHECK ((status='已审核' AND approved_time IS NOT NULL)
        OR (status IN ('草稿','已作废') AND approved_time IS NULL)),
    CONSTRAINT chk_import_bill_route CHECK (departure_port_id<>arrival_port_id AND (etd IS NULL OR eta IS NULL OR etd<=eta)),
    CONSTRAINT chk_import_bill_rows CHECK (JSON_TYPE(declarations)='ARRAY' AND JSON_LENGTH(declarations) BETWEEN 1 AND 50),
    CONSTRAINT chk_import_bill_deleted CHECK (deleted IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务往来·进口单';

-- status 取草稿、已审核、已作废。deleted 为 0 正常、1 已删除。作废保留历史，业务不提供删除入口。

-- 单批次只允许一个有效进口单，作废释放。原单留存历史申报资料。
CREATE TABLE finance_import_bill_claim (
    id bigint(20) unsigned NOT NULL COMMENT '采购入库主键',
    import_bill_id bigint(20) unsigned NOT NULL COMMENT '进口单主键',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_import_bill_claim_bill (import_bill_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务往来·有效进口单采购入库占用';

-- 同次分摊的每一笔费用分别关联，费用已作废仍保留关系。
CREATE TABLE finance_import_bill_fee (
    id bigint(20) unsigned NOT NULL COMMENT '进出口费用主键',
    import_bill_id bigint(20) unsigned NOT NULL COMMENT '进口单主键',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_import_bill_fee_bill (import_bill_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务往来·进口单转费用关系';

-- 三张新表均已成功创建且升级前确认未有同名布局后，才在同一连接登记一份独立空布局。
-- 初始布局须恰好新增一行。若布局失败或结果不明，保留已建结构，仅核对缺失项，禁止重放本文件。
START TRANSACTION;
SET @support_page_design_id = (SELECT COALESCE(MAX(id), 0) FROM support_page_design);
SET @support_page_design_id = @support_page_design_id + 1;
INSERT INTO support_page_design(id,resource_code,layout_text)
VALUES (@support_page_design_id,'financeImportBill','{"fields":[],"actions":[]}');
COMMIT;
