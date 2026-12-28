-- 外协加工单按制单和生产行追溯。仅对尚无两列的库执行，先停写并备份，两次 DDL 分别提交。
-- 历史订单及手工加工单保持空值。按生产号、生产行复用 idx_coop_production 和 idx_coop_production_line。
ALTER TABLE cooperation_document
    ADD COLUMN mps_id bigint unsigned NULL COMMENT '外协加工来源制单' AFTER production_id,
    ADD CONSTRAINT ck_coop_mps CHECK (mps_id IS NULL OR (kind='process' AND production_id IS NOT NULL));

ALTER TABLE cooperation_line
    ADD COLUMN mps_line_id bigint unsigned NULL COMMENT '外协产出对应制单配码行' AFTER production_line_id,
    ADD CONSTRAINT ck_coop_mps_line CHECK (mps_line_id IS NULL OR (line_type='OUTPUT' AND production_line_id IS NOT NULL));
-- 升级后核对两列、两个约束及原有行数。失败后核对已执行步骤，禁止盲目重放，必要时按同一备份点恢复。
