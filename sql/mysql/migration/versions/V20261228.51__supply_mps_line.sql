-- V20261228.51 生产执行关联制单配码行，前置 V20261228.50。
-- 核实备份及列不存在后执行一次。DDL 非事务，失败核对实际结构，不盲目重放。
-- 不从历史生产行反推制单，一行可能已经分批下达。新版本上线前须一并完成领退料等配套迁移。
ALTER TABLE supply_record
    ADD COLUMN mps_line_id bigint unsigned NULL COMMENT '生产制单配码行' AFTER production_id;
