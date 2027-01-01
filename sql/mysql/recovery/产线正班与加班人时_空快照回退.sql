-- 手工恢复专用，不参与版本自动升级。仅允许在刚升级、已有完整备份且持续停写时使用。
-- 先逐项确认表、两列和检查约束与本版本一致，客户端遇错即停止。已经使用快照时拒绝删列。
-- 先增加保护约束，在同一数据库中排除任何已保存快照并持续阻止两列新增取值。
ALTER TABLE supply_schedule_capacity
    ADD CONSTRAINT chk_schedule_empty_split_recovery
    CHECK (regular_person_hours IS NULL AND extra_person_hours IS NULL);

-- 第二条仅在上条成功后运行。保护约束不存在时整条 ALTER 失败，不能单独删除新列。
ALTER TABLE supply_schedule_capacity
    DROP CHECK chk_schedule_empty_split_recovery,
    DROP CHECK chk_schedule_hour_split,
    DROP COLUMN regular_person_hours,
    DROP COLUMN extra_person_hours;
