-- M08/Q05 采购收退货和短码盘点。仅在缺少以下四列及占码表的存量库运行一次，保留历史来源和人员权限。
-- 先备份，停写后核实结构、重复索引及剩余空间。DDL 隐式提交，异常时核对实际结构，禁止整批重放。
ALTER TABLE supply_record
    ADD COLUMN material_barcode varchar(100) DEFAULT NULL COMMENT '收货、入库和退货关联的卷码或供应商框码' AFTER batch,
    ADD COLUMN inbound_mode varchar(16) DEFAULT NULL COMMENT '采购入库来源处理方式' AFTER material_barcode,
    ADD COLUMN finance_checked tinyint unsigned NOT NULL DEFAULT 0 COMMENT '采购入库财务审核标志' AFTER inbound_mode,
    ADD COLUMN inspection_count_id bigint(20) unsigned DEFAULT NULL COMMENT '复检转短码盘点单主键' AFTER finance_checked;
-- inbound_mode 为空表示合格入库，FRAME 辅料整框，UNTESTED 未检，DEVIATION 不合格特采，REENTRY 红单回引。
-- finance_checked 取 0 未财审、1 已财审。唯一索引只限制有效收货条码，不限制同一条码下的分批入库与退货。
CREATE TABLE supply_receipt_barcode (
    id bigint(20) unsigned NOT NULL COMMENT '采购收货单主键',
    barcode varchar(100) NOT NULL COMMENT '已占用的卷码或供应商框码',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_supply_receipt_barcode (barcode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料供应链有效收货条码占用';
-- 验收核对旧单方式为空、财审为零，确认有效条码唯一。恢复须停写，整库还原到本版本前备份并同步还原应用。
