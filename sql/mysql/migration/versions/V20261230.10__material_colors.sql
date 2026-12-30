-- 作者：lzl。先停写物料和字典，备份原表。适用旧版物料色号字符串数组，含已删除档案。
-- 已启用和已停用的旧选项均保留原名。任一旧值不能唯一还原时，整批不更新。
-- 全库按物料主键、旧数组位置生成唯一的历史颜色行号；后续新增行由服务端生成。
WITH old_colors AS (
    SELECT m.id AS material_id, c.pos, JSON_UNQUOTE(c.raw_code) AS code, d.data_label AS color_name,
           ROW_NUMBER() OVER (ORDER BY m.id, c.pos) AS color_id,
           COUNT(*) OVER (PARTITION BY m.id, c.pos) AS matches_found,
           JSON_TYPE(c.raw_code) AS old_type, JSON_TYPE(m.colors) AS array_type
    FROM material_item m
    JOIN JSON_TABLE(m.colors, '$[*]' COLUMNS (pos FOR ORDINALITY, raw_code JSON PATH '$')) c
    LEFT JOIN (
        SELECT v.data_value, v.data_label
        FROM dict_data v JOIN dict k ON k.id = v.dict_id
        WHERE k.dict_code = 'material_color' AND k.deleted = 0 AND v.deleted = 0
    ) d ON CAST(d.data_value AS BINARY) = CAST(JSON_UNQUOTE(c.raw_code) AS BINARY)
), converted AS (
    SELECT material_id, pos,
           MIN(CASE WHEN array_type = 'ARRAY' AND old_type = 'STRING' AND matches_found = 1
                  AND CHAR_LENGTH(code) BETWEEN 1 AND 100 AND CHAR_LENGTH(color_name) BETWEEN 1 AND 100
                  THEN 1 ELSE 0 END) OVER () AS all_matched,
           JSON_ARRAYAGG(JSON_OBJECT('id', CAST(color_id AS CHAR), 'code', code,
                                    'name', color_name, 'sortOrder', pos - 1))
           OVER (PARTITION BY material_id ORDER BY pos ROWS BETWEEN UNBOUNDED PRECEDING AND UNBOUNDED FOLLOWING) AS color_rows
    FROM old_colors
)
UPDATE material_item m
JOIN converted c ON c.material_id = m.id AND c.pos = 1
SET m.colors = c.color_rows
WHERE c.all_matched = 1;

-- 必须为 0，否则保持停写，核查旧字典缺项、重复项或混合格式。
SELECT COUNT(*) AS unresolved_materials
FROM material_item m
WHERE m.colors IS NOT NULL AND (
    JSON_TYPE(m.colors) <> 'ARRAY' OR EXISTS (
        SELECT 1 FROM JSON_TABLE(m.colors, '$[*]' COLUMNS (entry_json JSON PATH '$')) c
        WHERE NOT (JSON_TYPE(c.entry_json) <=> 'OBJECT')
           OR NOT (JSON_TYPE(JSON_EXTRACT(c.entry_json, '$.id')) <=> 'STRING')
           OR NOT (JSON_TYPE(JSON_EXTRACT(c.entry_json, '$.code')) <=> 'STRING')
           OR NOT (JSON_TYPE(JSON_EXTRACT(c.entry_json, '$.name')) <=> 'STRING')
           OR JSON_EXTRACT(c.entry_json, '$.sortOrder') IS NULL
    )
);
