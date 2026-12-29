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

-- 以下只读核对适用 .96 及后续版本。已填双单位的卷必须有完整因子，计算侧四舍五入到 4 位。应为 0。
WITH measured AS (
    SELECT NULLIF(TRIM(v.supplier_unit),'') AS supplier_unit,
           NULLIF(v.input_unit,'') AS input_unit, NULLIF(v.rate_mode,'') AS rate_mode,
           CAST(NULLIF(v.roll_rate,'') AS DECIMAL(24,10)) AS rate_value,
           CAST(NULLIF(v.roll_qty,'') AS DECIMAL(46,32)) AS qty,
           CAST(NULLIF(v.supplier_qty,'') AS DECIMAL(46,32)) AS supplier_qty
    FROM supply_inspection_detail d
    JOIN JSON_TABLE(d.rolls, '$[*]' COLUMNS (
        supplier_unit VARCHAR(20) PATH '$.supplierUnit', input_unit VARCHAR(16) PATH '$.inputUnit',
        rate_mode VARCHAR(16) PATH '$.rateMode', roll_rate VARCHAR(32) PATH '$.rollRate',
        roll_qty VARCHAR(32) PATH '$.rollQuantity', supplier_qty VARCHAR(32) PATH '$.supplierMeasured'
    )) AS v ON TRUE
    WHERE d.deleted = 0
)
SELECT COUNT(*) AS invalid_dual_unit_rolls
FROM measured
WHERE (supplier_unit IS NOT NULL OR input_unit IS NOT NULL OR rate_mode IS NOT NULL
       OR rate_value IS NOT NULL OR supplier_qty IS NOT NULL)
  AND (supplier_unit IS NULL OR COALESCE(input_unit,'') NOT IN ('SUPPLIER','MATERIAL')
       OR COALESCE(rate_mode,'') NOT IN ('0','1') OR COALESCE(rate_value,0) <= 0
       OR COALESCE(qty,0) <= 0 OR COALESCE(supplier_qty,0) <= 0
       OR IF(input_unit = 'SUPPLIER',
             qty <> ROUND(IF(rate_mode = '0',supplier_qty * rate_value,supplier_qty / NULLIF(rate_value,0)),4),
             supplier_qty <> ROUND(IF(rate_mode = '0',qty / NULLIF(rate_value,0),qty * rate_value),4)));

-- 级别项目不得缺少判定依据，不能在同一行夹带数值型实测。应为 0。
SELECT COUNT(*) AS invalid_level_tests
FROM supply_inspection_detail d
JOIN JSON_TABLE(d.tests, '$[*]' COLUMNS (
    domain_value VARCHAR(300) PATH '$.levelValues', accepted VARCHAR(300) PATH '$.levelAccepted',
    measured_value VARCHAR(32) PATH '$.levelActual', numeric_value VARCHAR(32) PATH '$.testValue',
    lower_value VARCHAR(32) PATH '$.testMin', upper_value VARCHAR(32) PATH '$.testMax'
)) AS v ON TRUE
WHERE d.deleted = 0 AND COALESCE(NULLIF(v.domain_value,''),NULLIF(v.accepted,''),NULLIF(v.measured_value,'')) IS NOT NULL
  AND (NULLIF(TRIM(v.domain_value),'') IS NULL OR NULLIF(TRIM(v.accepted),'') IS NULL
       OR NULLIF(TRIM(v.measured_value),'') IS NULL OR NULLIF(v.numeric_value,'') IS NOT NULL
       OR NULLIF(v.lower_value,'') IS NOT NULL OR NULLIF(v.upper_value,'') IS NOT NULL);

-- 冲销检验后不得保留有效自动退单。收货不良指向原检验，采购退货指向入库，手工退单不参与。应为 0。
SELECT COUNT(*) AS invalid_active_inspection_returns
FROM supply_record t
LEFT JOIN supply_record q ON q.id = t.auto_return_of AND q.deleted = 0
WHERE t.deleted = 0 AND t.auto_return_of IS NOT NULL AND t.status IN ('DRAFT','APPROVED','POSTED')
  AND (q.id IS NULL OR q.kind NOT IN ('FabricQuality','AccessoryQuality') OR q.status <> 'APPROVED'
       OR NOT (q.warehouse_id <=> t.warehouse_id) OR NOT (q.material_id <=> t.material_id)
       OR NOT (q.rejected <=> t.quantity)
       OR NOT (COALESCE(q.source_type,'RECEIPT') = 'RECEIPT' AND t.kind = 'Reject' AND (q.id <=> t.source_id)
               OR COALESCE(q.source_type,'RECEIPT') = 'INBOUND' AND t.kind = 'Return' AND (q.source_id <=> t.source_id)));
