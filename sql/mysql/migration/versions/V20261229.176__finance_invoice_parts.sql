-- 依赖 V20261229.70 及 .71。停写并备份，确认 invoice_no 长度为 64 且无 invoice_amounts。
-- 一次性结构升级。原单票的 invoice_amounts 保持 NULL，无需拆分或回填，不改历史授权。
-- 失败时先检查列和迁移记录。降级前停写并恢复备份，不可截断已有分票号码。
ALTER TABLE finance_document
    MODIFY COLUMN invoice_no varchar(1300) DEFAULT NULL COMMENT '发票号码，分票按登记次序以顿号连接',
    ADD COLUMN invoice_amounts json DEFAULT NULL COMMENT '分票原币金额，按票号顺序保存，单票为空' AFTER invoice_amount;
