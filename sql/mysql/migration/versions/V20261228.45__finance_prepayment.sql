-- 仅适用于已完成 .35、仍有 chk_finance_origin 且尚无 chk_finance_origin_v45 的库。
-- 先停写、备份，核对表定义及原有行数。单条 ALTER 校验全部旧行，期间可能持有元数据锁。
-- 原十类来源及空值规则不变。复用 idx_finance_origin 和 finance_match 双向索引，不回填旧来源。
-- 失败先核对实际约束，按备份恢复。上线后如已有新来源，不可直接缩回旧白名单。
ALTER TABLE finance_line
    DROP CHECK chk_finance_origin,
    ADD CONSTRAINT chk_finance_origin_v45 CHECK (
        (source_type IS NULL AND source_id IS NULL) OR
        (source_type IS NOT NULL AND source_id IS NOT NULL AND source_id > 0 AND source_type IN (
            'SALE','SALE_RETURN','SUPPLY','COOP','receivablestatement','receivableopening',
            'receivableadjust','payablestatement','payableopening','payableadjust',
            'FABRIC_PURCHASE','ACCESSORY_PURCHASE','BUY','PROCESS','MATERIAL','payableexpense'
        ))
    );
-- finance_document.kind 新增 prepayment 预付款单。其明细 source_id 指向来源单头。
-- FABRIC_PURCHASE 面料采购、ACCESSORY_PURCHASE 辅料采购、BUY 成品外购、PROCESS 外协加工、MATERIAL 物料加工。
-- payout 付款单另可引用 payableexpense 正额应付异常费用单。finance_match 复用预付款核销，不重复记账。
