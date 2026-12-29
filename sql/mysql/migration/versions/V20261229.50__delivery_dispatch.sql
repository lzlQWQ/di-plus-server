-- 面辅料送货共用 supply_record，历史行均无条码、赠量、图片及签收联动。
-- 单次升级。已有下列任一列或同名索引时先核对结构，禁止重复执行。
-- 升级前备份 supply_record 与完整业务库。DDL 可能隐式提交，失败停写检查两张表，
-- 回退应用前导出新增条码、签收和关联单据，保留已发条码，使用同一时点完整备份恢复。
-- 主表已达索引预算，独立登记一卷一号，历史作废条码永久保留。
CREATE TABLE supply_delivery_barcode (
    id bigint(20) unsigned NOT NULL COMMENT '送货单主键',
    barcode varchar(18) NOT NULL COMMENT '送货卷匹条码',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_supply_delivery_barcode (barcode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='供应链送货卷匹条码唯一登记';
-- 条码登记与主单同一事务插入，禁止独立更新删除，审计与版本由 supply_record 和 supply_event 承载。
ALTER TABLE supply_record
    ADD COLUMN delivery_barcode varchar(18) DEFAULT NULL COMMENT '送货卷匹条码' AFTER roll_number,
    ADD COLUMN gift_quantity decimal(24,10) unsigned DEFAULT NULL COMMENT '本批实物数量中的赠量' AFTER delivery_barcode,
    ADD COLUMN delivery_images varchar(200) DEFAULT NULL COMMENT '按展示顺序保存送货图片文件主键' AFTER gift_quantity,
    ADD COLUMN signed_lot_id bigint(20) unsigned DEFAULT NULL COMMENT '签收时确认的已过账入库批次' AFTER delivery_images,
    ADD COLUMN signed_transfer_id bigint(20) unsigned DEFAULT NULL COMMENT '签收生成的调拨单' AFTER signed_lot_id,
    ADD COLUMN signed_issue_id bigint(20) unsigned DEFAULT NULL COMMENT '签收生成的加工领料单' AFTER signed_transfer_id;
