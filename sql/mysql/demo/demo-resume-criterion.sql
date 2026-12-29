-- 仅供获准开发环境演示。先执行 .153、.155，整份在同一会话中运行，失败时回滚并断开。
-- 以专用 ID 段一次新增九条公司级参数。三个数值模板初始停用，不影响转物测、库存、授权和公司设置。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_as_cs;
CREATE TEMPORARY TABLE demo_criterion_guard (
    ok tinyint unsigned NOT NULL CHECK (ok = 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs;
START TRANSACTION;
SET @qc = 862912291530000;
SET @mark = 'DEMO-Q153 物测与工艺多上级';
SET @exists_qc = (SELECT COUNT(*) FROM quality_criterion WHERE id BETWEEN @qc + 1 AND @qc + 9);
INSERT INTO demo_criterion_guard (ok)
SELECT DATABASE() IN ('di_plus','di_plus_rehearsal') AND (@exists_qc = 0 OR (@exists_qc = 9 AND COUNT(*) = 9))
FROM quality_criterion WHERE id BETWEEN @qc + 1 AND @qc + 9 AND remark = @mark AND deleted = 0;
INSERT INTO quality_criterion
    (id, kind, parent_id, extra_parent_ids, name, sort_order, physical_type, physical_min, physical_max,
     remark, disabled_flag, create_time)
SELECT @qc + r.n, r.kind, IF(r.p IS NULL, NULL, @qc + r.p),
       IF(r.extra_key IS NULL, NULL, JSON_ARRAY(CAST(@qc + r.extra_key AS UNSIGNED))), r.title, r.n, r.pt, r.lo, r.hi, @mark, r.inactive, NOW()
FROM (
    SELECT 1 AS n, 'CATEGORY' AS kind, NULL AS p, NULL AS extra_key, 'DEMO-独立物测' AS title, NULL AS pt, NULL AS lo, NULL AS hi, 0 AS inactive
    UNION ALL SELECT 2, 'ITEM', 1, NULL, 'DEMO-面料经向缩水率（%）', 'FABRIC', -3, 3, 1
    UNION ALL SELECT 3, 'ITEM', 1, NULL, 'DEMO-辅料拉力（N）', 'ACCESSORY', 50, NULL, 1
    UNION ALL SELECT 4, 'ITEM', 1, NULL, 'DEMO-成品水洗尺寸变化率（%）', 'FINISHED', -2, 2, 1
    UNION ALL SELECT 5, 'CRAFT', NULL, NULL, 'DEMO-车缝', NULL, NULL, NULL, 0
    UNION ALL SELECT 6, 'CRAFT', NULL, NULL, 'DEMO-锁边', NULL, NULL, NULL, 0
    UNION ALL SELECT 7, 'CONTENT', 5, 6, 'DEMO-线迹外观', NULL, NULL, NULL, 0
    UNION ALL SELECT 8, 'CONTENT', 6, NULL, 'DEMO-包边牢度', NULL, NULL, NULL, 0
    UNION ALL SELECT 9, 'BAD', 7, 8, 'DEMO-跳针', NULL, NULL, NULL, 0
) r
WHERE @exists_qc = 0;
INSERT INTO demo_criterion_guard (ok)
SELECT COUNT(*) = 9 FROM quality_criterion WHERE id BETWEEN @qc + 1 AND @qc + 9 AND remark = @mark AND deleted = 0;
COMMIT;
DROP TEMPORARY TABLE demo_criterion_guard;
