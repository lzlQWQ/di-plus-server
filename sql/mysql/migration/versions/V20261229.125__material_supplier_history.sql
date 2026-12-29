-- 已完成 .116 目录和 .124 迁移后执行一次。来源字段仅由受控迁移归档，旧档保留空值。
ALTER TABLE material_item
    ADD COLUMN purchase_unit_text varchar(100) NULL COMMENT '迁移前采购单位原文' AFTER purchase_unit_id,
    ADD COLUMN category_alias varchar(200) NULL COMMENT '迁移前分类别名' AFTER category_id,
    ADD COLUMN source_id varchar(192) NULL COMMENT '来源系统及原档案ID' AFTER category_alias,
    ADD COLUMN last_sync_time datetime NULL COMMENT '最近确认来源信息的时间' AFTER source_id;

-- 历史按转出时的旧主供方查询，不用报价、订单或当日供货组合倒推。
CREATE TABLE material_item_supplier_history (
    id bigint(20) unsigned NOT NULL COMMENT '主键',
    material_id bigint(20) unsigned NOT NULL COMMENT '物料档案',
    previous_supplier_id bigint(20) unsigned NOT NULL COMMENT '转出前供应商档案',
    next_supplier_id bigint(20) unsigned NULL COMMENT '新供方，解除关联时为空',
    material_version int unsigned NOT NULL COMMENT '变更落档后的物料版本',
    create_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time datetime NOT NULL COMMENT '创建时间',
    update_by bigint(20) unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time datetime DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_material_transfer (material_id, material_version),
    KEY idx_previous_supplier (previous_supplier_id, material_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='物料模块：面辅料主供方转出历史';
