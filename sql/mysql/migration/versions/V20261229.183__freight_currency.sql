-- 依赖 V20261229.38。报价及审核快照均保留未标币种的历史记录，不按本位币或供应商默认值回填。
ALTER TABLE basic_freight
    ADD COLUMN currency_id BIGINT UNSIGNED NULL COMMENT '报价币种档案，未标币种时为空' AFTER price,
    ADD KEY idx_freight_currency (currency_id, deleted);

ALTER TABLE basic_freight_history
    ADD COLUMN currency_id BIGINT UNSIGNED NULL COMMENT '审核时的报价币种档案，未标币种时为空' AFTER price,
    ADD KEY idx_freight_history_currency (currency_id);
