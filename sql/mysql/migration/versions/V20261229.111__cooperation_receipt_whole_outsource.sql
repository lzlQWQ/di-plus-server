-- 整件外协入库达量结案，前置 V20261229.32。停写备份 cooperation_document 后执行。
-- 升级前核对 trade_order 中 stock_close_kind='processin' 行数为 0，否则暂停升级并核对既有自动结案的原始依据。
-- 旧单不按现行档案推定过账时状态。NULL 为未记录，0 为非整件，1 为整件，冲销保留原值，重新过账时重新确定。
ALTER TABLE cooperation_document
    ADD COLUMN whole_outsource_at_post TINYINT UNSIGNED NULL COMMENT '外协入库过账时是否整件外发' AFTER source_id,
    ADD CONSTRAINT chk_cooperation_receipt_whole CHECK (
        whole_outsource_at_post IS NULL OR (kind='processin' AND whole_outsource_at_post IN (0,1)));
-- 核对旧行均为 NULL。DDL 独立提交，失败先核验结构，按备份与对应代码版本一起恢复。
