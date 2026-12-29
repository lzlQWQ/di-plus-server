-- 前置 V20261229.180。停写进出口发票，确认旧有效票有来源行、无跨票重复或损坏的合票数组。
-- 原主表已达五个辅助索引，保留原有单号、占用、来源和范围索引。按出库行本身作为唯一占用主键。
CREATE TABLE finance_trade_fee_claim (
    id BIGINT(20) UNSIGNED NOT NULL COMMENT '被占用的销售出库货品行主键',
    trade_fee_id BIGINT(20) UNSIGNED NOT NULL COMMENT '有效出口发票主键',
    create_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    create_time DATETIME NOT NULL COMMENT '创建时间',
    update_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '更新人',
    update_time DATETIME DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_trade_fee_claim_document (trade_fee_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs COMMENT='财务往来·有效出口发票货品行占用';

-- 老单取单行，合票数组已含首行。重复占用必须令整条回填失败，禁止静默跳过。
INSERT INTO finance_trade_fee_claim (id, trade_fee_id, create_by, create_time, update_by, update_time)
SELECT item.line_id, f.id, f.create_by, f.create_time, f.update_by, f.update_time
FROM finance_trade_fee f
JOIN JSON_TABLE(COALESCE(f.invoice_line_ids, JSON_ARRAY(f.source_line_id)), '$[*]'
    COLUMNS (line_id BIGINT UNSIGNED PATH '$' ERROR ON EMPTY ERROR ON ERROR)) AS item
WHERE f.kind = '出口发票' AND f.deleted = 0 AND f.status <> '已作废';
-- 核验有效票逐行与占用一一对应，已作废无占用，升级应用后恢复写入。
-- DDL 隐式提交，中断先核查结构、版本和数据。若仅建表成功，修复源数据后单独补回填。
-- 恢复时保持停写，协调回退兼容应用和库，保留原票及已发生的业务增量。
