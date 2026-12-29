-- 仅核对。先执行 V20261229.180，暂停业务写入。第一段在 .184 前运行，第二段在 .184 后运行。
-- 有效票和有效行允许为零。invalid_headers、invalid_sources、duplicate_lines 都必须为零。
WITH invoices AS (
    SELECT f.id, f.source_id, f.source_line_id, f.invoice_line_ids, f.claim_key
    FROM finance_trade_fee f
    WHERE f.deleted = 0 AND f.kind = '出口发票' AND f.status <> '已作废'
), items AS (
    SELECT i.id, i.source_id, x.line_id
    FROM invoices i
    JOIN JSON_TABLE(COALESCE(i.invoice_line_ids, JSON_ARRAY(i.source_line_id)), '$[*]'
        COLUMNS (line_id BIGINT UNSIGNED PATH '$' ERROR ON EMPTY ERROR ON ERROR)) AS x
)
SELECT (SELECT COUNT(*) FROM invoices) AS active_invoices,
       COUNT(*) AS active_lines,
       (SELECT COUNT(*) FROM invoices i
        WHERE i.source_id IS NULL OR i.source_line_id IS NULL OR i.claim_key IS NULL
           OR i.claim_key <> CONCAT('S:', i.source_line_id)
           OR (i.invoice_line_ids IS NOT NULL AND
               (JSON_TYPE(i.invoice_line_ids) <> 'ARRAY' OR JSON_LENGTH(i.invoice_line_ids) NOT BETWEEN 2 AND 50
                OR NOT (JSON_UNQUOTE(JSON_EXTRACT(i.invoice_line_ids, '$[0]')) <=> CAST(i.source_line_id AS CHAR))))) AS invalid_headers,
       COUNT(*) - COUNT(l.id) AS invalid_sources,
       COUNT(*) - COUNT(DISTINCT x.line_id) AS duplicate_lines
FROM items x
LEFT JOIN stock_document d ON d.id = x.source_id AND d.deleted = 0 AND d.kind = 'sale' AND d.status = 'POSTED'
LEFT JOIN stock_line l ON l.id = x.line_id AND l.document_id = d.id AND l.deleted = 0;

-- 仅在 .184 后运行。claimed_lines 与 active_lines 应相同，missing_or_wrong 必须为零。
WITH items AS (
    SELECT f.id, x.line_id
    FROM finance_trade_fee f
    JOIN JSON_TABLE(COALESCE(f.invoice_line_ids, JSON_ARRAY(f.source_line_id)), '$[*]'
        COLUMNS (line_id BIGINT UNSIGNED PATH '$' ERROR ON EMPTY ERROR ON ERROR)) AS x
    WHERE f.deleted = 0 AND f.kind = '出口发票' AND f.status <> '已作废'
)
SELECT (SELECT COUNT(*) FROM finance_trade_fee_claim) AS claimed_lines,
       COUNT(*) AS active_lines,
       COUNT(*) - COUNT(c.id) AS missing_or_wrong
FROM items x
LEFT JOIN finance_trade_fee_claim c ON c.id = x.line_id AND c.trade_fee_id = x.id;
