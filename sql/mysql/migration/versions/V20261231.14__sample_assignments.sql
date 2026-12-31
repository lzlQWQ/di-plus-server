-- 主线 V20261231.14，依赖 V20261231.13，在 V20261231.15 的裁剪工票打印操作前执行。
-- 核对 sql/mysql/README.md 的样衣配码派工升级说明。停写、备份，检查列与约束均不存在后仅执行一次。
-- 不从工作号、姓名、颜色名称、尺码或相似件数推断既有明细。历史两列保持 NULL。
-- 按样单和单据类型定位有效排期及报工，再按单头读取明细，沿用 idx_sample_order 和 idx_sample_lines。
ALTER TABLE sample_line
    ADD COLUMN order_line_id bigint(20) unsigned DEFAULT NULL COMMENT '样品订单配码行' AFTER repair_line_id,
    ADD COLUMN schedule_line_id bigint(20) unsigned DEFAULT NULL COMMENT '样板排期任务行' AFTER order_line_id,
    ADD CONSTRAINT chk_sample_assignment_keys CHECK (
        (order_line_id IS NULL OR order_line_id<>id)
        AND (schedule_line_id IS NULL OR
            (order_line_id IS NOT NULL AND schedule_line_id<>id AND schedule_line_id<>order_line_id))
    );
