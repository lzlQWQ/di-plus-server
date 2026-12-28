-- 只读。V20261228.53 后执行，三个异常计数均应为 0。未指定制单的既有记录不做推断。
SELECT COUNT(*) AS bad_notice_issue
FROM notice_allocation a
JOIN notice_document d ON d.id=a.document_id AND d.deleted=0 AND d.source_type='plan'
JOIN supply_record s ON a.target_kind='Issue' AND a.target_id=s.id AND s.deleted=0 AND s.kind='Issue'
WHERE NOT (d.mps_id <=> s.mps_id);

SELECT COUNT(*) AS bad_material_refund
FROM supply_record r
JOIN supply_record s ON r.source_id=s.id AND s.deleted=0 AND s.kind IN ('Issue','Extra')
WHERE r.deleted=0 AND r.kind='Refund' AND NOT (s.mps_id <=> r.mps_id);

SELECT COUNT(*) AS missing_mps_production
FROM supply_record s
LEFT JOIN mps_order m ON m.id=s.mps_id AND m.production_id=s.order_id AND m.deleted=0
WHERE s.deleted=0 AND s.kind IN ('Issue','Extra','Refund') AND s.mps_id IS NOT NULL AND m.id IS NULL;
