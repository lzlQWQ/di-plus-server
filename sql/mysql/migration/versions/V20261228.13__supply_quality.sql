-- 在 V20261228.12 后执行。先停写并备份，检查本表四列均不存在；本 DDL 不可重放。
-- 旧来料质检和其他业务原值保留，四列默认空。核对列类型及旧单行数，异常时保持停写并按备份恢复。
ALTER TABLE supply_record
    ADD COLUMN inspector_id bigint(20) unsigned NULL COMMENT '检验员' AFTER defect,
    ADD COLUMN inspection_type varchar(16) NULL COMMENT '检验方式' AFTER inspector_id,
    ADD COLUMN sample_quantity decimal(36,10) unsigned NULL COMMENT '实抽数量' AFTER inspection_type,
    ADD COLUMN inspection_items text NULL COMMENT '检验项目与实测记录' AFTER sample_quantity;
-- kind 追加 FabricQuality 面料检验单、AccessoryQuality 辅料检验单。inspection_type 为 FULL 全检或 SAMPLE 抽检。
