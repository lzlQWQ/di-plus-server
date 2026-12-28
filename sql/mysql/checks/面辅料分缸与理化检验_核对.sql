-- 只读，升级至 .68 后执行。新增列 3，检查约束 2。
SELECT (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND (table_name,column_name) IN (
          ('supply_record','quality_customer_id'), ('supply_record','quality_plan_id'),
          ('supply_inspection_detail','tests'))) AS added_columns,
       (SELECT COUNT(*) FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE() AND constraint_type = 'CHECK' AND enforced = 'YES'
          AND (table_name,constraint_name) IN (
          ('supply_record','chk_supply_quality_reference'),
          ('supply_inspection_detail','chk_supply_inspection_tests'))) AS added_checks;

-- 历史方案可为空。已有方案必须是对应种类的已发布版本，生效日不晚于送检日，匹配指定客户或全局。应为 0。
SELECT COUNT(*) AS invalid_quality_plan
FROM supply_record r
LEFT JOIN quality_plan p ON p.id = r.quality_plan_id AND p.deleted = 0 AND p.published = 1
WHERE r.quality_plan_id IS NOT NULL
  AND (p.id IS NULL OR r.biz_date IS NULL OR p.effective_date > r.biz_date
       OR p.kind <> IF(r.kind = 'FabricQuality','FABRIC','ACCESSORY')
       OR (p.customer_id IS NOT NULL AND NOT (p.customer_id <=> r.quality_customer_id)));

-- 有理化明细时须关联检验单，免检不得填写，最多 200 行。应为 0。
SELECT COUNT(*) AS invalid_test_groups
FROM supply_inspection_detail d
LEFT JOIN supply_record r ON r.id = d.inspection_id
WHERE JSON_TYPE(d.tests) <> 'ARRAY' OR JSON_LENGTH(d.tests) > 200
   OR (JSON_LENGTH(d.tests) > 0 AND (r.id IS NULL OR r.kind NOT IN ('FabricQuality','AccessoryQuality')
       OR r.inspection_type = 'EXEMPT'));

-- 有色组或色差时必须登记缸号。应为 0。
SELECT COUNT(*) AS missing_dye_lot
FROM supply_inspection_detail d
JOIN JSON_TABLE(d.rolls, '$[*]' COLUMNS (
    dye_lot varchar(64) PATH '$.dyeLot', shade varchar(64) PATH '$.shade', delta_e varchar(32) PATH '$.deltaE'
)) AS v ON TRUE
WHERE NULLIF(TRIM(v.dye_lot),'') IS NULL
  AND (NULLIF(TRIM(v.shade),'') IS NOT NULL OR NULLIF(TRIM(v.delta_e),'') IS NOT NULL);
