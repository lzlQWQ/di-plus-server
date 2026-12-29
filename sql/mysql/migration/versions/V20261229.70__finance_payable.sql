-- V20261228.45 之后、.71 之前停写备份并核验目标列均不存在。各列为空保留原流程，不回填或授予权限。
-- 仅执行一次。DDL 分步提交，中断或版本回退需停写核对并恢复备份。调价前金额保留退货方向。
ALTER TABLE finance_document
    ADD COLUMN submit_time datetime DEFAULT NULL COMMENT '提交时间' AFTER reverse_time,
    ADD COLUMN finance_approve_time datetime DEFAULT NULL COMMENT '财审时间' AFTER submit_time,
    ADD COLUMN manager_approve_time datetime DEFAULT NULL COMMENT '主管审批时间' AFTER finance_approve_time,
    ADD COLUMN cashier_approve_time datetime DEFAULT NULL COMMENT '出纳复核时间' AFTER manager_approve_time,
    ADD COLUMN invoice_no varchar(64) DEFAULT NULL COMMENT '发票号码' AFTER cashier_approve_time,
    ADD COLUMN invoice_amount decimal(17,2) unsigned DEFAULT NULL COMMENT '发票金额' AFTER invoice_no,
    ADD COLUMN invoice_approve_time datetime DEFAULT NULL COMMENT '发票审核时间' AFTER invoice_amount,
    ADD COLUMN due_date date DEFAULT NULL COMMENT '付款到期日' AFTER invoice_approve_time;

ALTER TABLE finance_line
    ADD COLUMN original_amount decimal(14,2) DEFAULT NULL COMMENT '调价前金额' AFTER reason,
    ADD COLUMN confirm_time datetime DEFAULT NULL COMMENT '明细确认时间' AFTER original_amount;
