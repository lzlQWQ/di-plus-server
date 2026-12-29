-- 依赖 V20261229.14。备份并停写后执行，失败恢复两表。既有单据不回填图片、工艺和用料信息。
ALTER TABLE finished_inspection
    ADD prenatal_images varchar(200) DEFAULT NULL COMMENT '产前图片文件编号' AFTER defect_images;
ALTER TABLE finished_inspection_line
    ADD craft_position varchar(160) DEFAULT NULL COMMENT '检验工艺部位' AFTER major_defects,
    ADD craft_images varchar(200) DEFAULT NULL COMMENT '工艺图片文件编号' AFTER craft_position,
    ADD bom_id bigint(20) unsigned DEFAULT NULL COMMENT '来源用料明细' AFTER craft_images,
    ADD bom_inspected tinyint unsigned DEFAULT NULL COMMENT '用料是否已检' AFTER bom_id,
    ADD CONSTRAINT chk_finished_craft CHECK (kind='CRAFT' OR (craft_position IS NULL AND craft_images IS NULL)),
    ADD CONSTRAINT chk_finished_bom CHECK ((kind='MATERIAL' AND bom_inspected IN (0,1))
        OR (bom_id IS NULL AND bom_inspected IS NULL));
-- bom_inspected 0 未检、1 已检，空值表示未记录。沿用检验单及检验明细索引按已审来源查找上次结果。
-- 验收不同来源配码的历史结果、撤审回退、图片独立授权及工艺字段保存。
