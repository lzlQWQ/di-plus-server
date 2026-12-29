-- 依赖 .70。停写备份后一次执行。原数据默认沿用旧流程，不回填历史审批时间。
-- DDL 中断先核实列及已写入单据，回退须停写恢复备份。
ALTER TABLE finance_document
    ADD COLUMN review_required tinyint unsigned NOT NULL DEFAULT 0 COMMENT '启用应付提交复核流程' AFTER due_date,
    ADD CONSTRAINT chk_finance_review_required CHECK (review_required IN (0, 1));
-- review_required 0 历史或已授权自动审批，1 需提交和逐级复核。普通入口不得直接写入。
