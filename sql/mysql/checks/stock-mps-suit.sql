-- DI Plus 安装 V20261228.87 及后续库存版本后执行。只读核查，三个异常数均应为 0。
-- 先检查发生过拆单的行，防止没有创建样例时将零异常误判为已验证。
SELECT COUNT(*) AS issued_child_lines
FROM mps_line ml
JOIN mps_order mo ON mo.id=ml.order_id AND mo.deleted=0 AND mo.status!='VOID'
WHERE ml.deleted=0 AND ml.set_item_id IS NOT NULL;

-- 报工、入库与制单子件不可串款、串色码、串生产订单，整套不得再收一次。
SELECT COUNT(*) AS invalid_child_receipts
FROM stock_line l
JOIN stock_document d ON d.id=l.document_id AND d.kind='selfin' AND d.deleted=0
    AND d.status IN ('DRAFT','APPROVED','POSTED')
JOIN supply_record r ON r.id=l.progress_id AND r.kind='Progress' AND r.deleted=0
LEFT JOIN mps_line ml ON ml.id=l.mps_line_id AND ml.deleted=0
LEFT JOIN mps_order mo ON mo.id=ml.order_id AND mo.deleted=0
WHERE l.deleted=0 AND EXISTS (
    SELECT 1 FROM mps_line a
    JOIN mps_order h ON h.id=a.order_id AND h.deleted=0 AND h.status!='VOID'
    WHERE a.production_line_id=r.production_id AND a.deleted=0 AND a.set_item_id IS NOT NULL
) AND (ml.set_item_id IS NULL OR mo.id IS NULL OR mo.status='VOID'
    OR NOT (r.mps_line_id <=> ml.id) OR NOT (r.order_id <=> mo.production_id)
    OR NOT (r.production_id <=> ml.production_line_id) OR NOT (r.style_id <=> ml.item_id)
    OR NOT (l.style_id <=> ml.item_id) OR NOT (l.sku_id <=> ml.child_sku_id));

-- 同一制单配码行仅有一份额度。外协退回只有过账后释放。
WITH issued AS (
    SELECT ml.id,ml.quantity FROM mps_line ml
    JOIN mps_order mo ON mo.id=ml.order_id AND mo.deleted=0 AND mo.status!='VOID'
    WHERE ml.deleted=0 AND ml.set_item_id IS NOT NULL
), outsourced AS (
    SELECT i.id, r.id AS receipt_id, r.quantity FROM issued i
    JOIN cooperation_line a ON a.mps_line_id=i.id AND a.line_type='OUTPUT' AND a.deleted=0
    JOIN cooperation_line r ON r.source_line_id=a.id AND r.deleted=0
    JOIN cooperation_document h ON h.id=r.document_id AND h.kind='processin' AND h.deleted=0
        AND h.status IN ('DRAFT','APPROVED','POSTED')
), movements AS (
    SELECT i.id,l.quantity FROM issued i
    JOIN stock_line l ON l.mps_line_id=i.id AND l.deleted=0
    JOIN stock_document d ON d.id=l.document_id AND d.kind='selfin' AND d.deleted=0
        AND d.status IN ('DRAFT','APPROVED','POSTED')
    UNION ALL
    SELECT id,quantity FROM outsourced
    UNION ALL
    SELECT o.id,-r.quantity FROM outsourced o
    JOIN cooperation_line r ON r.source_line_id=o.receipt_id AND r.deleted=0
    JOIN cooperation_document d ON d.id=r.document_id AND d.kind='processreturn' AND d.deleted=0 AND d.status='POSTED'
)
SELECT COUNT(*) AS invalid_child_usage
FROM issued i
JOIN (SELECT id,SUM(quantity) AS used_quantity FROM movements GROUP BY id) u ON u.id=i.id
WHERE u.used_quantity>i.quantity OR u.used_quantity<0;

-- 同一报工可拆分多个库位，但合格上限不能被重复使用。
SELECT COUNT(*) AS exceeded_progress
FROM supply_record r
JOIN mps_line ml ON ml.id=r.mps_line_id AND ml.deleted=0 AND ml.set_item_id IS NOT NULL
JOIN (
    SELECT l.progress_id,SUM(l.quantity) AS used_quantity FROM stock_line l
    JOIN stock_document d ON d.id=l.document_id AND d.kind='selfin' AND d.deleted=0
        AND d.status IN ('DRAFT','APPROVED','POSTED')
    WHERE l.deleted=0 GROUP BY l.progress_id
) u ON u.progress_id=r.id
WHERE r.kind='Progress' AND r.deleted=0 AND u.used_quantity>r.quantity-COALESCE(r.rejected,0);
