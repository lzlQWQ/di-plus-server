-- 采购分期和预付款自动化。原单无归属标记，继续按手工单处理。
-- 发布前停写并备份 trade_order_installment、trade_order 及迁移记录。若中断，停写核对两表实际列及记录，按同一备份点恢复后重试，禁止重放或手工补记版本。
-- 启用后须先核对关联预付款和财务流水，禁止直接删列。
-- payment_trigger 取值 SAVE 保存、APPROVE 审核，NULL 表示手工计划。
ALTER TABLE trade_order_installment
    ADD COLUMN payment_trigger VARCHAR(12) NULL COMMENT '自动分期触发节点' AFTER remark;

-- auto_prepayment_stage 取值 approve 采购审核、finance 采购财审。采购主键行锁和空关联条件共同防重。
ALTER TABLE trade_order
    ADD COLUMN auto_prepayment_id BIGINT UNSIGNED NULL COMMENT '本轮自动预付款单主键' AFTER pay_type,
    ADD COLUMN auto_prepayment_version INT UNSIGNED NULL COMMENT '自动流程结束时的预付款版本' AFTER auto_prepayment_id,
    ADD COLUMN auto_prepayment_stage VARCHAR(12) NULL COMMENT '预付款触发节点' AFTER auto_prepayment_version;
