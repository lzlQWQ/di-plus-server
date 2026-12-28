-- 品质管理 · 区分送检批量与本次实检件数。前置 V20261228.70，停写备份后执行。
-- 确认 finished_inspection 已存在且无 batch_qty，历史仅登记实检件数，以该值回填最小已知送检量。
-- 旧数据若累计超过配码，保留历史值，禁止增加占用。复检及作废单不占用初检批量。
-- 若升级中断请停止写入、核对列定义和约束，恢复备份后重试。DDL 隐式提交，禁止直接重跑。
ALTER TABLE finished_inspection
    ADD COLUMN batch_qty int unsigned DEFAULT NULL COMMENT '送检件数' AFTER line_quantity,
    MODIFY COLUMN inspection_qty int unsigned NOT NULL COMMENT '实检件数';

UPDATE finished_inspection
SET batch_qty = inspection_qty
WHERE batch_qty IS NULL;

ALTER TABLE finished_inspection
    MODIFY COLUMN batch_qty int unsigned NOT NULL COMMENT '送检件数',
    ADD CONSTRAINT chk_finished_batch CHECK (inspection_qty <= batch_qty AND batch_qty <= line_quantity);
-- 验收检查 batch_qty 非空且实检件数不大于送检件数，合格与不良件数之和仍等于实检件数。
