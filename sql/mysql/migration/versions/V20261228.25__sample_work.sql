-- 依赖 V20261225.08。停写并备份 sample_document、sample_line；上线前确认新增列和索引尚不存在。
-- 手工及历史工资的两列均为空。关联工资以进度或产能主键逐行占用，作废、删行只释放占用键。
ALTER TABLE sample_line
    ADD COLUMN work_line_id bigint unsigned NULL COMMENT '工资来源进度或产能行' AFTER source_id,
    ADD COLUMN active_work_line_id bigint unsigned NULL COMMENT '草稿和已审工资占用来源行' AFTER work_line_id,
    ADD UNIQUE KEY uk_sample_active_work (active_work_line_id),
    ADD KEY idx_sample_worker (employee_id, deleted, document_id);
-- 验收：旧工资行数及金额不变，重复占用拒绝，作废后释放。失败停写并恢复同一时间点的两表备份。
