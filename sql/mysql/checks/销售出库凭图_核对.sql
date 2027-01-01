-- .36 只读核对。停写期间对比前后，单据数量、版本和首图数量必须一致。不返回文件标识和预览地址。
SELECT kind, COUNT(*) AS document_count, COUNT(receipt_image) AS first_images,
       SUM(version) AS version_sum, SUM(deleted) AS deleted_count
FROM stock_document WHERE kind IN ('sale','selfin') GROUP BY kind ORDER BY kind;

-- 前置应同时存在 receipt_image 和 receipt_origin_id，新增列与约束不存在。升级后附图列可空，长度 179。
SELECT column_name, column_type, is_nullable, column_default, character_set_name, collation_name,
       (SELECT table_collation FROM information_schema.tables
        WHERE table_schema = DATABASE() AND table_name = 'stock_document') AS expected_table_collation
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'stock_document'
  AND column_name IN ('receipt_image','receipt_origin_id','receipt_image_extras')
ORDER BY ordinal_position;
SELECT table_name, constraint_name, constraint_type, enforced
FROM information_schema.table_constraints
WHERE constraint_schema = DATABASE() AND constraint_name = 'chk_stock_sale_proof_images';

-- 仅升级后执行。启用业务前两项都为零。启用后仅第一项可增加。
SELECT COUNT(*) AS with_extra_images,
       COUNT(CASE WHEN kind <> 'sale' OR receipt_origin_id IS NOT NULL OR receipt_image IS NULL
                    OR receipt_image <= 0 OR CHAR_LENGTH(receipt_image_extras) NOT BETWEEN 1 AND 179
                  THEN 1 END) AS invalid_records
FROM stock_document WHERE receipt_image_extras IS NOT NULL;
