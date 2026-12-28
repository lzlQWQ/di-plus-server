-- 报价单可选款色、款码快照，仅适用已有 sample_document 且未添加下列字段的库。
-- 执行前先备份，确认两个字段和约束均不存在。历史报价均不回填，不推测客户专价。
ALTER TABLE sample_document
    ADD COLUMN quote_color varchar(120) NULL COMMENT '报价款色名称' AFTER customer_id,
    ADD COLUMN quote_size varchar(120) NULL COMMENT '报价款码名称' AFTER quote_color,
    ADD CONSTRAINT chk_sample_quote_variants CHECK (
        kind = 'quote' OR (quote_color IS NULL AND quote_size IS NULL)
    );
-- 验收：原记录两列均空，授权报价可选本款启用颜色和尺码。非报价单不得带入。
-- DDL 不重复执行。发生中断先核对两列及约束，必要时恢复同一时点的备份并复核。
