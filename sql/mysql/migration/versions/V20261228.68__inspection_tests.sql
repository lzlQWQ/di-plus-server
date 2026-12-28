-- 依赖 V20261228.34 和 .67。先备份供给主单与检验明细，检查列和约束尚不存在。
-- 不回填旧检验客户或方案，历史卷记录允许无缸号、色组和色差值，中途失败须核对已执行 DDL。
ALTER TABLE supply_record
    ADD COLUMN quality_customer_id bigint(20) unsigned NULL COMMENT '检验客户主键' AFTER inspection_type,
    ADD COLUMN quality_plan_id bigint(20) unsigned NULL COMMENT '送检日锁定的方案版本主键' AFTER quality_customer_id,
    ADD CONSTRAINT chk_supply_quality_reference CHECK (
        (quality_customer_id IS NULL AND quality_plan_id IS NULL) OR kind IN ('FabricQuality','AccessoryQuality')
    );

ALTER TABLE supply_inspection_detail
    ADD COLUMN tests json NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '理化项目、单位、上下限和实测值' AFTER flaws,
    ADD CONSTRAINT chk_supply_inspection_tests CHECK (JSON_TYPE(tests)='ARRAY' AND JSON_LENGTH(tests)<=200);
