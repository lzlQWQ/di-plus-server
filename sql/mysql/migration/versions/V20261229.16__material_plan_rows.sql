-- 依赖物料计划审核字段。停写并备份 trade_order、trade_order_bom，同一连接遇错停止，不回填历史整单审核状态。
-- 行键按 BOM 主键和生产配码行主键组合。字段和操作权限由本批统一核查，默认不授予。
-- 恢复时停写并恢复备份及匹配版本，不可直接删除部分审核记录。
ALTER TABLE trade_order
    ADD COLUMN material_plan_rows JSON NULL COMMENT '物料计划部分审核行键' AFTER material_plan_approved,
    ADD COLUMN material_confirmed_rows JSON NULL COMMENT '物料计划确认备料行键' AFTER material_plan_rows;

-- 旧单不推断物料来源和备料标记。空来源按非库存处理，空备料标记按普通需求处理。
-- 物料来源按旧顺序对应采购、加工、客供、厂供、库存、代购、包料。
-- 备料标记 0 普通用料，1 备料。
ALTER TABLE trade_order_bom
    ADD COLUMN mate_source VARCHAR(24) NULL COMMENT '订单用料来源' AFTER usage_name,
    ADD COLUMN spare_flag TINYINT UNSIGNED NULL COMMENT '是否备料' AFTER mate_source,
    ADD CONSTRAINT chk_trade_order_bom_mate_source
        CHECK (mate_source IS NULL OR mate_source IN ('采购', '加工', '客供', '厂供', '库存', '代购', '包料')),
    ADD CONSTRAINT chk_trade_order_bom_spare CHECK (spare_flag IS NULL OR spare_flag IN (0, 1));
