-- 依赖 V20261228.19。确认当前库尚无 po 列与同名约束，备份表后仅执行一次。
-- 历史客户价和等级价均保留空 PO。沿用规格及目标索引，查询先按规格和客户收窄。
-- 中断后核对表定义，勿直接重放。恢复先导出新增专价，停写后按备份恢复，不向旧应用暴露专价。
ALTER TABLE product_customer_price
    ADD COLUMN po varchar(100) DEFAULT NULL COMMENT '销售明细 PO，空表示通用价' AFTER customer_id,
    ADD CONSTRAINT chk_customer_price_po CHECK (po IS NULL OR (customer_id IS NOT NULL AND CHAR_LENGTH(TRIM(po)) > 0));
