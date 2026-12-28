-- .54 隔离库与升级后核对。首行应为 YES，以下异常数均应为 0。历史空来源不做推断。
SELECT IS_NULLABLE FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='stock_line' AND COLUMN_NAME='mps_line_id';

SELECT COUNT(*) AS invalid_finished_source
FROM stock_line l
JOIN stock_document d ON d.id=l.document_id AND d.deleted=0
LEFT JOIN mps_line ml ON ml.id=l.mps_line_id AND ml.deleted=0
WHERE l.deleted=0 AND l.mps_line_id IS NOT NULL AND d.status!='VOID'
  AND (l.material_id IS NOT NULL OR ml.id IS NULL OR NOT (l.style_id <=> ml.item_id));

SELECT COUNT(*) AS mismatched_progress
FROM stock_line l
JOIN stock_document d ON d.id=l.document_id AND d.deleted=0 AND d.kind='selfin'
LEFT JOIN supply_record p ON p.id=l.progress_id AND p.kind='Progress' AND p.deleted=0
WHERE l.deleted=0 AND d.status!='VOID' AND NOT (l.mps_line_id <=> p.mps_line_id);

-- 在首次开放授权前核对成品台账制单号。迁移不应给角色或个人自动授予该字段。
SELECT (SELECT COUNT(*) FROM role_field_permission
        WHERE deleted=0 AND resource_code='stockFinished' AND field_code='mpsNo') AS role_grants,
       (SELECT COUNT(*) FROM user_direct_permission
        WHERE deleted=0 AND resource_code='stockFinished' AND field_code='mpsNo') AS direct_grants;
