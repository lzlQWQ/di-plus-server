-- 前置 .16。验收申购类别、采购来源及按生产明细键保存的分摊。中断后按备份恢复。
ALTER TABLE trade_order
    MODIFY COLUMN party_id BIGINT UNSIGNED NULL COMMENT '供应商或客户',
    ADD COLUMN request_type VARCHAR(16) NULL COMMENT '申购类别' AFTER kind;
-- request_type 为 ORDER 订单需求、SUPPLEMENT 补料、INDEPENDENT 独立申购。
ALTER TABLE trade_order_line
    ADD COLUMN requisition_line_id BIGINT UNSIGNED NULL COMMENT '申购明细' AFTER source_line_ids,
    ADD COLUMN demand_shares JSON NULL COMMENT '生产明细键与分摊数量' AFTER requisition_line_id,
    ADD INDEX idx_req_line (requisition_line_id,deleted),
    ADD INDEX idx_production_bom_line (source_order_id,source_bom_id,deleted);

-- 只有已明确保存用料行、生产明细键的旧直采才参与回填。按明细件数比例，末行吸收舍入差。
UPDATE trade_order_line p JOIN (
    SELECT purchase_id,JSON_OBJECTAGG(line_id,CAST(part AS CHAR)) shares FROM (
        SELECT purchase_id,line_id,
            IF(seq=cnt,quantity-COALESCE(SUM(piece) OVER (PARTITION BY purchase_id ORDER BY seq
                ROWS BETWEEN UNBOUNDED PRECEDING AND 1 PRECEDING),0),piece) part
        FROM (
            SELECT l.id purchase_id,d.id line_id,k.seq,l.quantity,COUNT(*) OVER(PARTITION BY l.id) cnt,
                TRUNCATE(CAST(l.quantity*d.quantity AS DECIMAL(56,24)) /
                    NULLIF(SUM(d.quantity) OVER(PARTITION BY l.id),0),8) piece
            FROM trade_order_line l
            JOIN JSON_TABLE(l.source_line_ids, '$[*]' COLUMNS(seq FOR ORDINALITY,src BIGINT PATH '$')) k
            JOIN trade_order_line d ON d.id=k.src AND d.order_id=l.source_order_id
            WHERE l.source_bom_id IS NOT NULL AND l.deleted=0
        ) weights
    ) pieces GROUP BY purchase_id
) mapped ON mapped.purchase_id=p.id SET p.demand_shares=mapped.shares;
