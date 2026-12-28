-- 仅用于已有 V20261228.30 且尚无下述列的开发库。停写备份，按顺序执行，失败须核对实际结构再恢复。
-- 已有财务单据无对账来源，保持原有余额；不根据旧凭据推测历史收付款。
ALTER TABLE finance_document
    ADD COLUMN settled tinyint unsigned NOT NULL DEFAULT 0 COMMENT '对账结算状态' AFTER receipt_no,
    ADD CONSTRAINT chk_finance_settled CHECK (settled = 0 OR
       (settled = 1 AND kind IN ('receivablestatement', 'payablestatement') AND status = 'POSTED'));
-- settled：0 未结算、1 已结算。kind 新增 receivablestatement 应收对账、payablestatement 应付对账、receipt 收款、payout 付款。
-- 按来源分组累计在用额度，避免核销、冲销或追溯单据时扫描全部明细。
ALTER TABLE finance_line
    ADD COLUMN source_type varchar(32) DEFAULT NULL COMMENT '业务来源类别' AFTER seq,
    ADD COLUMN source_id bigint(20) unsigned DEFAULT NULL COMMENT '来源单据或业务行主键' AFTER source_type,
    ADD INDEX idx_finance_origin (source_type,source_id,deleted,document_id),
    ADD CONSTRAINT chk_finance_origin CHECK ((source_type IS NULL AND source_id IS NULL) OR
        (source_type IS NOT NULL AND source_id IS NOT NULL AND source_id > 0 AND source_type IN
         ('SALE','SALE_RETURN','SUPPLY','COOP','receivablestatement','receivableopening',
          'receivableadjust','payablestatement','payableopening','payableadjust')));
-- source_type：SALE 销售行、SALE_RETURN 退货行、SUPPLY 应付结算、COOP 外协结算行；其余为对应财务单据 kind。
