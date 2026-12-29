-- 依赖既有外协单据。仅物料加工产出可挂原生产订单 BOM，旧行无可靠来源不回填。
-- 维护窗口备份后执行一次。回退时先导出使用新来源的单据与明细，保留字段并停用新入口。
-- 额度查询按既有订单单头索引限制单据，再以既有 document_id 索引查明细，不按来源 BOM 全表检索。
ALTER TABLE cooperation_line
    ADD COLUMN source_bom_id bigint(20) unsigned DEFAULT NULL COMMENT '物料加工产出的生产订单用料行主键' AFTER production_line_id,
    ADD CONSTRAINT chk_cooperation_bom_output CHECK (source_bom_id IS NULL OR line_type = 'OUTPUT');
