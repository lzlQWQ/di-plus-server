-- 仅供 .43 完成后的主线。停写后核对原 26 列、五个业务 CHECK 及备份。DDL 隐式提交，只执行一次。
-- 现有计时工单保留已核定总小时和金额。没有现场确认的正班、加班分项时，两列均保持空。
ALTER TABLE workpay_hours
    ADD COLUMN regular_hours decimal(10,8) unsigned DEFAULT NULL COMMENT '正班小时，缺少明细时为空' AFTER hours,
    ADD COLUMN overtime_hours decimal(10,8) unsigned DEFAULT NULL COMMENT '加班小时，缺少明细时为空' AFTER regular_hours,
    ADD CONSTRAINT ck_wh_split CHECK (
        (regular_hours IS NULL AND overtime_hours IS NULL)
        OR (regular_hours IS NOT NULL AND overtime_hours IS NOT NULL AND regular_hours + overtime_hours = hours)
    );
