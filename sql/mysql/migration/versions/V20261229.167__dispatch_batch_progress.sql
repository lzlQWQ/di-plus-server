-- 工序派工。依赖 V20261229.55，已有签收单仅有整单签收，不推断历史返工次数。
ALTER TABLE dispatch_job
    ADD COLUMN received_quantity decimal(18,6) unsigned DEFAULT NULL COMMENT '本次交接累计签收件数' AFTER received_at,
    ADD COLUMN repaired_quantity decimal(18,6) unsigned DEFAULT NULL COMMENT '本轮返工累计修复件数' AFTER rework_quantity;

UPDATE dispatch_job
SET received_quantity = quantity
WHERE status = 'RECEIVED' AND received_quantity IS NULL;

-- 依赖 V20261229.47。保留原检验总数、阶段、缺陷及项目来源限制，仅允许已出结果时分批累计修复。
-- 原检查与新检查同一条 ALTER 切换，不留下缺少约束的写入窗口。
ALTER TABLE quality_workshop
    DROP CHECK chk_workshop_quantity,
    ADD CONSTRAINT chk_workshop_batch_quantity CHECK (inspection_qty > 0 AND (repaired_qty = 0 OR (status = 'RESULT' AND repaired_qty <= bad_qty)) AND
        ((status IN ('DRAFT','ASSIGNED','VOID') AND bad_qty IS NULL AND accepted_qty IS NULL) OR
         (status IN ('CONFIRMED','RESULT') AND bad_qty IS NOT NULL AND accepted_qty IS NOT NULL AND
          bad_qty + accepted_qty = inspection_qty AND (bad_qty = 0 OR CHAR_LENGTH(TRIM(COALESCE(defect,''))) > 0))));
