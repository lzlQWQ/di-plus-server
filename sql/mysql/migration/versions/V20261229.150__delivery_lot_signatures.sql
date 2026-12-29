-- 依赖 V20261229.50，须停写送货、采购入库、调拨及加工领料。先备份并核实旧签收均有真实已过账入库。
-- 一次性建表，旧签收按原入库主键迁移。重复执行将在 CREATE TABLE 处终止，禁止在有新签收后重放回填。
-- 回退前保留全部新签收及目标单，按同一时点完整备份恢复，不能单独删除签收关系。
CREATE TABLE supply_delivery_signature (
    id bigint(20) unsigned NOT NULL COMMENT '已签收入库单主键',
    delivery_id bigint(20) unsigned NOT NULL COMMENT '送货单主键',
    quantity decimal(36,10) unsigned NOT NULL COMMENT '签收时入库实物量',
    transfer_id bigint(20) unsigned DEFAULT NULL COMMENT '联动调拨单',
    issue_id bigint(20) unsigned DEFAULT NULL COMMENT '代工领料单',
    create_by bigint(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_delivery_signature_source (delivery_id),
    UNIQUE KEY uk_delivery_signature_transfer (transfer_id),
    UNIQUE KEY uk_delivery_signature_issue (issue_id),
    CONSTRAINT ck_delivery_signature_target CHECK (transfer_id IS NULL OR issue_id IS NULL),
    CONSTRAINT ck_delivery_signature_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='供应链送货当前有效的逐批签收关联';

-- 不按批号猜测关系。缺失、已冲销或跨来源批次通过非空和正数约束阻断整条插入。
INSERT INTO supply_delivery_signature
    (id, delivery_id, quantity, transfer_id, issue_id, create_by, create_time)
SELECT d.signed_lot_id, d.id, COALESCE(i.quantity, 0), d.signed_transfer_id, d.signed_issue_id,
       COALESCE(d.update_by, d.create_by), COALESCE(d.update_time, d.create_time)
FROM supply_record d
LEFT JOIN supply_record i ON i.id = d.signed_lot_id AND i.kind = 'Inbound' AND i.status = 'POSTED'
    AND i.deleted = 0 AND i.purchase_id = d.purchase_id AND i.material_id = d.material_id
    AND i.batch = d.batch AND i.quantity <= d.quantity
WHERE d.deleted = 0 AND d.kind IN ('FabricDelivery', 'AccessoryDelivery') AND d.signed_lot_id IS NOT NULL;
