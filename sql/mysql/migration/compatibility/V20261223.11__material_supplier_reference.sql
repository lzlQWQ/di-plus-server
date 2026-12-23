-- 面辅料共享主表。旧数据按原名保存，禁止按同名往来单位猜测绑定。
ALTER TABLE material_item
    ADD COLUMN supplier_id BIGINT(20) UNSIGNED NULL COMMENT '关联供应商，空表示手填' AFTER process_unit_id,
    ADD INDEX idx_material_supplier (supplier_id, deleted);
