-- 只读。停写后在 .50 和 .60 各运行一次。各查询只依赖 .50 已有字段。
-- 1. 6 个新增列、2 张新增表、5 个检查约束。版本起点应全为 0，终点分别为 6、2、5。
SELECT
    (SELECT COUNT(*) FROM information_schema.columns
      WHERE table_schema=DATABASE() AND (table_name,column_name) IN (
        ('supply_record','mps_line_id'),('supply_record','mps_id'),('supply_record','schedule_locked'),
        ('cooperation_document','mps_id'),('cooperation_line','mps_line_id'),('stock_line','mps_line_id')
      )) AS added_columns,
    (SELECT COUNT(*) FROM information_schema.tables
      WHERE table_schema=DATABASE() AND table_name IN ('supply_schedule_capacity','mps_cost')) AS added_tables,
    (SELECT COUNT(*) FROM information_schema.table_constraints
      WHERE constraint_schema=DATABASE() AND constraint_type='CHECK' AND enforced='YES'
        AND (table_name,constraint_name) IN (
            ('supply_record','chk_supply_schedule_locked'),('cooperation_document','ck_coop_mps'),
            ('cooperation_line','ck_coop_mps_line'),('mps_cost','chk_mps_cost_revision'),
            ('mps_cost','chk_mps_cost_confirmed')
        )) AS added_checks;

-- 2. 核对 .44 转单唯一键、同一目标是否重复、指定制单是否属于同一订单且配码行存在。
-- 只有结果依次为 1、0、0 才能按后两列预计行数升级。发现异常先检查历史转单，不推断或补写。
WITH issue_bindings AS (
    SELECT s.id,d.mps_id,s.order_id,s.style_line_id
      FROM supply_record s
      JOIN notice_allocation a ON a.target_kind='Issue' AND a.target_id=s.id
      JOIN notice_document d ON d.id=a.document_id AND d.source_type='plan' AND d.source_id=s.order_id AND d.deleted=0
      JOIN notice_line l ON l.id=a.line_id AND l.document_id=d.id AND l.bom_id=s.bom_id AND l.style_line_id=s.style_line_id
     WHERE s.kind='Issue' AND s.deleted=0 AND d.mps_id IS NOT NULL
)
SELECT
    (SELECT COUNT(*) FROM (
        SELECT index_name FROM information_schema.statistics
         WHERE table_schema=DATABASE() AND table_name='notice_allocation'
           AND index_name='uk_notice_target' AND non_unique=0
         GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='target_kind,target_id'
    ) AS unique_indexes) AS unique_target,
    (SELECT COUNT(*)-COUNT(DISTINCT id) FROM issue_bindings) AS duplicate_targets,
    (SELECT COUNT(*) FROM issue_bindings i WHERE NOT EXISTS (
        SELECT 1 FROM mps_order h JOIN mps_line l ON l.order_id=h.id AND l.deleted=0
         WHERE h.id=i.mps_id AND h.production_id=i.order_id AND h.deleted=0
           AND l.production_line_id=i.style_line_id
    )) AS invalid_sources,
    (SELECT COUNT(*) FROM issue_bindings) AS expected_issues,
    (SELECT COUNT(*) FROM supply_record r JOIN issue_bindings i ON i.id=r.source_id
      WHERE r.kind='Refund' AND r.deleted=0) AS expected_refunds;

-- 3. 升级前后各表行数须相同。业务状态、数量、版本、流水与授权明细另与备份逐项核对。
SELECT
    (SELECT COUNT(*) FROM supply_record) AS execution_rows,
    (SELECT COUNT(*) FROM cooperation_document) AS cooperation_heads,
    (SELECT COUNT(*) FROM cooperation_line) AS cooperation_lines,
    (SELECT COUNT(*) FROM stock_line) AS stock_lines,
    (SELECT COUNT(*) FROM supply_event) AS stock_events,
    (SELECT COUNT(*) FROM finance_entry) AS finance_entries;
