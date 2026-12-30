-- 作者：lzl。DiPlus 开发库 di_plus：只读核对有效档案。四字节字符无法写回 utf8mb3。
-- 前后比较索引及原有约束。空码、重码、缺归属或超长均须核实，不改原值。
SELECT table_name, index_name, non_unique, GROUP_CONCAT(COALESCE(column_name, expression) ORDER BY seq_in_index) AS key_parts
FROM information_schema.statistics
WHERE table_schema = 'di_plus'
  AND table_name IN ('customer_archive', 'archive_sync_action', 'archive_sync_link', 'archive_sync_receipt')
GROUP BY table_name, index_name, non_unique ORDER BY table_name, index_name;

-- target_kind 统一标注衣智表名；old_count 和 new_count 分别按衣智与 DiPlus 排序规则统计。
-- trimmed_count 只提示去首尾空格的风险；max_len 指对端可容纳的字符数。
WITH records AS (
  SELECT 'ba_customer' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 255 AS max_len FROM di_plus.customer_archive WHERE deleted = 0
  UNION ALL
  SELECT 'ba_mate' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM di_plus.material_item WHERE deleted = 0
  UNION ALL
  SELECT 'ba_depot' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 20 AS max_len FROM di_plus.partner_archive WHERE deleted = 0 AND archive_type = 2
  UNION ALL
  SELECT 'ba_provider' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 40 AS max_len FROM di_plus.partner_archive WHERE deleted = 0 AND archive_type = 1
  UNION ALL
  SELECT 'ba_brand' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM di_plus.product_brand WHERE deleted = 0
  UNION ALL
  SELECT 'ba_item' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM di_plus.product_item WHERE deleted = 0
  UNION ALL
  SELECT 'ba_item_colors' AS target_kind, id, item_id AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 80 AS max_len FROM di_plus.product_item_color WHERE deleted = 0
  UNION ALL
  SELECT 'ba_item_sizes' AS target_kind, id, item_id AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 20 AS max_len FROM di_plus.product_item_size WHERE deleted = 0
  UNION ALL
  SELECT 'ba_item_catgory' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM di_plus.product_category WHERE deleted = 0
  UNION ALL
  SELECT 'ba_mate_category' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM di_plus.material_category WHERE deleted = 0
  UNION ALL
  SELECT 'ba_provider_catgory' AS target_kind, id, category_type AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM di_plus.partner_category WHERE deleted = 0
  UNION ALL
  SELECT 'ba_warehouse' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 255 AS max_len FROM di_plus.basic_warehouse WHERE deleted = 0
  UNION ALL
  SELECT 'ba_location' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM di_plus.basic_location WHERE deleted = 0
  UNION ALL
  SELECT 'ba_delivery_address' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM di_plus.basic_delivery_address WHERE deleted = 0
  UNION ALL
  SELECT 'ba_delivery_company' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM di_plus.basic_delivery_company WHERE deleted = 0
  UNION ALL
  SELECT 'ba_delivery_company_category' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 20 AS max_len FROM di_plus.basic_delivery_category WHERE deleted = 0
  UNION ALL
  SELECT 'ba_size_part_category' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM di_plus.product_size_part_category WHERE deleted = 0
  UNION ALL
  SELECT 'ba_craft' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 20 AS max_len FROM di_plus.product_craft WHERE deleted = 0
  UNION ALL
  SELECT 'ba_craft_catgory' AS target_kind, id, 0 AS parent_id, code COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM di_plus.product_craft_category WHERE deleted = 0
), counts AS (
  SELECT target_kind, id, parent_id, raw_code, max_len,
         COUNT(*) OVER (PARTITION BY target_kind, parent_id, raw_code) AS old_count,
         COUNT(*) OVER (PARTITION BY target_kind, parent_id, raw_code COLLATE utf8mb4_0900_as_cs) AS new_count,
         COUNT(*) OVER (PARTITION BY target_kind, parent_id, TRIM(raw_code) COLLATE utf8mb4_0900_as_cs) AS trimmed_count
  FROM records
)
SELECT target_kind, id, parent_id, CHAR_LENGTH(raw_code) AS code_length, max_len,
       old_count, new_count, trimmed_count
FROM counts
WHERE raw_code IS NULL OR TRIM(raw_code) = '' OR CHAR_LENGTH(raw_code) > max_len
   OR parent_id IS NULL OR old_count > 1 OR new_count > 1 OR trimmed_count > 1
   OR (target_kind <> 'ba_delivery_company_category' AND HEX(raw_code) REGEXP '^([0-9A-F]{2})*F[0-4]')
ORDER BY target_kind, id;

-- 这些索引不含删除条件。历史删除行也可能占用目标编码，首次导入前逐条核对。
SELECT 'material_item' AS kind, id FROM di_plus.material_item WHERE deleted = 1
UNION ALL
SELECT 'product_brand' AS kind, id FROM di_plus.product_brand WHERE deleted = 1
UNION ALL
SELECT 'product_category' AS kind, id FROM di_plus.product_category WHERE deleted = 1
UNION ALL
SELECT 'product_item' AS kind, id FROM di_plus.product_item WHERE deleted = 1
UNION ALL
SELECT 'product_item_color' AS kind, id FROM di_plus.product_item_color WHERE deleted = 1
UNION ALL
SELECT 'product_item_size' AS kind, id FROM di_plus.product_item_size WHERE deleted = 1;

-- 历史来源标记仅作核查线索，含已删记录。无标记也不能据此推定本地原建。
SELECT 'customer_archive' AS kind, id, deleted FROM di_plus.customer_archive
WHERE source_tenant_id IS NOT NULL OR source_id IS NOT NULL
UNION ALL
SELECT 'partner_archive', id, deleted FROM di_plus.partner_archive
WHERE source_tenant_id IS NOT NULL OR source_id IS NOT NULL
UNION ALL
SELECT 'partner_category', id, deleted FROM di_plus.partner_category
WHERE source_tenant_id IS NOT NULL OR source_id IS NOT NULL
UNION ALL
SELECT 'material_item', id, deleted FROM di_plus.material_item WHERE source_id IS NOT NULL;

-- V20261230.10 前置核对：旧颜色数组内重复色号、超量、缺少唯一字典项或超长均应先核对。
WITH old_colors AS (
    SELECT m.id, t.pos, JSON_UNQUOTE(t.entry_json) AS code, JSON_LENGTH(m.colors) AS row_count,
           COUNT(*) OVER (PARTITION BY m.id, CAST(JSON_UNQUOTE(t.entry_json) AS BINARY)) AS copies
    FROM di_plus.material_item m
    JOIN JSON_TABLE(m.colors, '$[*]' COLUMNS (pos FOR ORDINALITY, entry_json JSON PATH '$')) t
    WHERE JSON_TYPE(t.entry_json) = 'STRING'
)
SELECT c.id, c.pos, c.copies, c.row_count, COUNT(v.id) AS matched
FROM old_colors c LEFT JOIN (
    SELECT d.id, d.data_value, d.data_label FROM di_plus.dict_data d
    JOIN di_plus.dict k ON k.id = d.dict_id
    WHERE k.dict_code = 'material_color' AND k.deleted = 0 AND d.deleted = 0
) v ON CAST(v.data_value AS BINARY) = CAST(c.code AS BINARY)
GROUP BY c.id, c.pos, c.copies, c.row_count, c.code
HAVING c.copies > 1 OR c.row_count > 100 OR COUNT(v.id) <> 1
    OR CHAR_LENGTH(c.code) NOT BETWEEN 1 AND 100 OR MAX(CHAR_LENGTH(v.data_label)) NOT BETWEEN 1 AND 100;
