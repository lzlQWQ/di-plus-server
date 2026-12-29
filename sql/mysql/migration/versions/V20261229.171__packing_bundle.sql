-- 装箱计划保留库存来源、内箱和单件归属，同一外箱仅在联合过账时建立。
-- .64 已应用、有效来源唯一键完好且 stock_packing 尚无 bundle_code 时执行一次。
-- 有效计划按 active_source 唯一索引定位，释放重复的来源查询索引，保留全部唯一约束。
ALTER TABLE stock_packing
    DROP INDEX idx_stock_packing_doc,
    ADD COLUMN bundle_code varchar(40) DEFAULT NULL COMMENT '跨计划合箱外箱码，整箱冲销后释放' AFTER mark,
    ADD KEY idx_stock_packing_bundle (bundle_code);
