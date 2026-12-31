-- 作者：lzl。衣智测试库 cy：只读核对租户 171。部门与外厂共享唯一键，须一并查重。
-- 前后比较索引及原有约束。空码、重码、缺归属或超长均须核实，不改原值。
SELECT table_name, index_name, non_unique, GROUP_CONCAT(COALESCE(column_name, expression) ORDER BY seq_in_index) AS key_parts
FROM information_schema.statistics
WHERE table_schema = 'cy'
  AND table_name IN ('ba_customer', 'ba_mate', 'ba_depot', 'ba_brand', 'ba_delivery_address', 'ba_delivery_company', 'ba_item_catgory', 'ba_size_part_category', 'ba_provider_category_relation', 'ba_factory_category_relation', 'archive_sync_link', 'archive_sync_receipt')
GROUP BY table_name, index_name, non_unique ORDER BY table_name, index_name;

-- target_kind 统一标注衣智表名；old_count 和 new_count 分别按衣智与 DiPlus 排序规则统计。
-- trimmed_count 只提示去首尾空格的风险；max_len 指对端可容纳的字符数。
WITH records AS (
  SELECT 'ba_customer' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 255 AS max_len FROM cy.ba_customer WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_mate' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 80 AS max_len FROM cy.ba_mate WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_depot' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 64 AS max_len FROM cy.ba_depot WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_provider' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 64 AS max_len FROM cy.ba_provider WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_brand' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 64 AS max_len FROM cy.ba_brand WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_item' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 64 AS max_len FROM cy.ba_item WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_item_colors' AS target_kind, id, item_id AS parent_id, CONVERT(color_code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 64 AS max_len FROM cy.ba_item_colors WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_item_sizes' AS target_kind, id, item_id AS parent_id, CONVERT(size_code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 64 AS max_len FROM cy.ba_item_sizes WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_item_catgory' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 64 AS max_len FROM cy.ba_item_catgory WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_mate_category' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 32 AS max_len FROM cy.ba_mate_category WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_provider_catgory' AS target_kind, id, category_type AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 64 AS max_len FROM cy.ba_provider_catgory WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_warehouse' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 255 AS max_len FROM cy.ba_warehouse WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_location' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM cy.ba_location WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_delivery_address' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 48 AS max_len FROM cy.ba_delivery_address WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_delivery_company' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 48 AS max_len FROM cy.ba_delivery_company WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_delivery_company_category' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 48 AS max_len FROM cy.ba_delivery_company_category WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_size_part_category' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM cy.ba_size_part_category WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_craft' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM cy.ba_craft WHERE tenant_id = 171
  UNION ALL
  SELECT 'ba_craft_category' AS target_kind, id, 0 AS parent_id, CONVERT(code USING utf8mb4) COLLATE utf8mb4_general_ci AS raw_code, 50 AS max_len FROM cy.ba_craft_category WHERE tenant_id = 171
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
ORDER BY target_kind, id;

-- 建档来源仍须与历史导入记录核对，旧系统的外部来源字段只提供线索。
SELECT 'ba_customer' AS kind, id FROM cy.ba_customer
WHERE tenant_id = 171 AND (out_source_id IS NOT NULL OR out_tenant_id IS NOT NULL)
UNION ALL
SELECT 'ba_depot' AS kind, id FROM cy.ba_depot
WHERE tenant_id = 171 AND (out_source_id IS NOT NULL OR out_tenant_id IS NOT NULL)
UNION ALL
SELECT 'ba_provider' AS kind, id FROM cy.ba_provider
WHERE tenant_id = 171 AND (out_source_id IS NOT NULL OR out_tenant_id IS NOT NULL)
UNION ALL
SELECT 'ba_item' AS kind, id FROM cy.ba_item
WHERE tenant_id = 171 AND (out_source_id IS NOT NULL OR out_tenant_id IS NOT NULL)
UNION ALL
SELECT 'ba_item_catgory' AS kind, id FROM cy.ba_item_catgory
WHERE tenant_id = 171 AND (out_source_id IS NOT NULL OR out_tenant_id IS NOT NULL)
UNION ALL
SELECT 'ba_mate' AS kind, id FROM cy.ba_mate
WHERE tenant_id = 171 AND (out_source_id IS NOT NULL OR out_tenant_id IS NOT NULL);

-- 共享发号器只比较全表主键上界，不把其他租户的业务行纳入同步。
SELECT sequence_name, value, 2147483647 - value AS remaining,
       (SELECT MAX(id) FROM cy.ba_customer) AS global_max_id
FROM cy.sm_sequence WHERE sequence_name = 'ba_customer';

-- 无主键关联必须能按所属对象和分类唯一定位。
SELECT 'ba_provider_category_relation' AS kind, provider_id AS owner_id, category_id, COUNT(*) AS duplicates
FROM cy.ba_provider_category_relation WHERE tenant_id = 171
GROUP BY provider_id, category_id HAVING COUNT(*) > 1
UNION ALL
SELECT 'ba_factory_category_relation', factory_id, category_id, COUNT(*)
FROM cy.ba_factory_category_relation WHERE tenant_id = 171
GROUP BY factory_id, category_id HAVING COUNT(*) > 1;

-- 仅展示需人工核对的来源行号。同号异名有效，按原文字节核对，不拆分逗号，不删除空格。
WITH color_rows AS (
    SELECT mate_id, id,
           TRIM(COALESCE(color_code, '')) = '' AND TRIM(COALESCE(color_name, '')) = '' AS is_blank,
           COUNT(*) OVER (PARTITION BY mate_id, CAST(COALESCE(color_code,'') AS BINARY),
                                CAST(COALESCE(color_name,'') AS BINARY)) AS copies,
           COUNT(*) OVER (PARTITION BY mate_id) AS row_count
    FROM cy.ba_mate_colors WHERE tenant_id = 171 AND state = 1
)
SELECT mate_id, id AS color_id, is_blank, copies, row_count
FROM color_rows WHERE is_blank OR copies > 1 OR row_count > 100
ORDER BY mate_id, id;

-- T09：按编号交叉核对已审工艺库与迪加草稿，不能用名称推断对应。
SELECT b.id, b.catgory_id, b.state, c.id IS NULL AS missing_category, b.check_time IS NULL AS missing_time
FROM cy.ba_craft_bank b
LEFT JOIN cy.ba_craft_catgory c ON c.tenant_id=b.tenant_id AND c.id=b.catgory_id
LEFT JOIN cy.archive_sync_link l ON l.local_scope='171' AND l.kind='product_pattern' AND l.local_key=CAST(b.id AS CHAR)
WHERE b.tenant_id=171 AND l.id IS NULL ORDER BY b.id;

-- 规格归属、重复条码与不能无损换算的生产工时。仅输出档案编号及异常标记。
WITH sku AS (
    SELECT s.id, s.item_id, s.color_id, s.size_id, s.barcode, s.is_delete, s.cost_price, s.tag_price, s.out_price,
           COUNT(*) OVER (PARTITION BY CONVERT(s.barcode USING utf8mb4) COLLATE utf8mb4_0900_as_cs) AS copies
    FROM cy.ba_sku s WHERE s.tenant_id=171
)
SELECT s.id, s.item_id, s.copies, c.id IS NULL AS missing_color, z.id IS NULL AS missing_size
FROM sku s
LEFT JOIN cy.ba_item_colors c ON c.tenant_id=171 AND c.item_id=s.item_id AND c.id=s.color_id
LEFT JOIN cy.ba_item_sizes z ON z.tenant_id=171 AND z.item_id=s.item_id AND z.id=s.size_id
WHERE s.copies>1 OR c.id IS NULL OR z.id IS NULL OR COALESCE(TRIM(s.barcode),'')=''
    OR s.is_delete=1 OR LEAST(COALESCE(s.cost_price,0),COALESCE(s.tag_price,0),COALESCE(s.out_price,0))<0;
SELECT id FROM cy.ba_item WHERE tenant_id=171 AND (work_hours<0 OR MOD(work_hours*10000,60)<>0);

-- 衣智通过品牌编码区分同款同色同码。名称不符或款内对应不唯一时，不能降级为普通规格。
SELECT s.id, s.item_id, COUNT(ib.id) AS brand_matches
FROM cy.ba_sku s
LEFT JOIN cy.ba_brand b ON b.tenant_id=s.tenant_id AND BINARY b.code=BINARY s.brand_code
    AND (COALESCE(TRIM(s.brand),'')='' OR BINARY b.name=BINARY s.brand)
LEFT JOIN cy.ba_item_brand ib ON ib.tenant_id=s.tenant_id AND ib.item_id=s.item_id AND ib.brand_id=b.id
WHERE s.tenant_id=171 AND (COALESCE(TRIM(s.brand_code),'')<>'' OR COALESCE(TRIM(s.brand),'')<>'')
GROUP BY s.id, s.item_id HAVING COUNT(ib.id)<>1;
SELECT i.id, COUNT(*) AS brand_count
FROM cy.ba_item i JOIN cy.ba_item_brand ib ON ib.tenant_id=i.tenant_id AND ib.item_id=i.id
LEFT JOIN cy.ba_brand b ON b.tenant_id=i.tenant_id AND b.id=ib.brand_id
WHERE i.tenant_id=171 GROUP BY i.id
HAVING COUNT(*)>1 AND SUM(IF(TRIM(i.brand)<>'' AND b.name=i.brand,1,0))<>1;
SELECT i.id FROM cy.ba_item i WHERE i.tenant_id=171
    AND COALESCE(BINARY i.size_unit,'') NOT IN ('cm','CM','英寸','in','inch')
    AND EXISTS (SELECT 1 FROM cy.ba_item_part_size p WHERE p.tenant_id=i.tenant_id AND p.item_id=i.id);
