-- 采购进度逐行结案，原采购单据与原进度历史保持不变。
-- 停写备份后先完成 V20261229.99，并核对 chk_purchase_reply_review 已存在。
ALTER TABLE purchase_progress_event
    DROP CHECK chk_purchase_reply_review,
    ADD COLUMN line_closed_at datetime NULL COMMENT '行结案时间' AFTER reply_reminded_at,
    ADD COLUMN line_closed_by varchar(100) NULL COMMENT '行结案人' AFTER line_closed_at,
    ADD COLUMN line_close_reason varchar(500) NULL COMMENT '行结案说明' AFTER line_closed_by,
    ADD CONSTRAINT chk_purchase_line_review CHECK (
        (`action` = 'REVIEW' AND reviewed = 1 AND reviewer_id IS NOT NULL AND review_time IS NOT NULL)
        OR (`action` IN ('NOTE','UNREVIEW','REPLY','CANCEL_REPLY','REMIND','CLOSE_LINE','REOPEN_LINE')
            AND reviewed = 0 AND reviewer_id IS NULL AND review_time IS NULL)
    ),
    ADD CONSTRAINT chk_purchase_line_closed CHECK (
        (line_closed_at IS NULL AND line_closed_by IS NULL AND line_close_reason IS NULL AND `action` <> 'CLOSE_LINE')
        OR (line_closed_at IS NOT NULL AND line_closed_by IS NOT NULL AND `action` <> 'REOPEN_LINE')
    );
-- 核验结案、复核、反结案历史是否连续。升级中断时恢复升级前备份。
