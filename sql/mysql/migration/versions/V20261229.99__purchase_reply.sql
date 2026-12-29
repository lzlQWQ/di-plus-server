-- 采购回复超时与站内催复。原事件保留，旧记录无登记或催复时间。
-- 停写后先备份并核对原约束 chk_purchase_progress_review 与事件版本唯一键。
-- 新动作与跟进备注一样只在未复核时进入。登记和撤销追加快照，不回写旧记录。
ALTER TABLE purchase_progress_event
    DROP CHECK chk_purchase_progress_review,
    ADD COLUMN reply_over_days int unsigned NULL COMMENT '超时天数' AFTER remark5,
    ADD COLUMN reply_points decimal(12,4) unsigned NULL COMMENT '超时扣分' AFTER reply_over_days,
    ADD COLUMN reply_reason varchar(500) NULL COMMENT '超时原因' AFTER reply_points,
    ADD COLUMN reply_registered_at datetime NULL COMMENT '超时登记时间' AFTER reply_reason,
    ADD COLUMN reply_reminded_at datetime NULL COMMENT '站内催复时间' AFTER reply_registered_at,
    ADD CONSTRAINT chk_purchase_reply_review CHECK (
        (`action` = 'REVIEW' AND reviewed = 1 AND reviewer_id IS NOT NULL AND review_time IS NOT NULL)
        OR (`action` IN ('NOTE','UNREVIEW','REPLY','CANCEL_REPLY','REMIND')
            AND reviewed = 0 AND reviewer_id IS NULL AND review_time IS NULL)
    ),
    ADD CONSTRAINT chk_purchase_reply_values CHECK (
        (reply_registered_at IS NULL AND reply_over_days IS NULL AND reply_points IS NULL
          AND reply_reason IS NULL AND reply_reminded_at IS NULL AND `action` NOT IN ('REPLY','REMIND'))
        OR (reply_registered_at IS NOT NULL AND reply_over_days IS NOT NULL AND reply_over_days > 0
            AND (reply_points IS NULL OR reply_points >= 0) AND `action` <> 'CANCEL_REPLY'
            AND (`action` <> 'REMIND' OR reply_reminded_at IS NOT NULL))
    );
-- 核对采购进度列表、复核及超时登记撤销。异常时恢复备份，不删除留痕。
