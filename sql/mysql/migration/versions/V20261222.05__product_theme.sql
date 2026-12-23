-- 只追加共享选项，不改写款号历史文本。主题用字典键，其余七类仍用字典项 ID。
SET @theme_id = (SELECT COALESCE(MAX(id), 0) + 1 FROM dict);
INSERT INTO dict (id, dict_name, dict_code, remark)
VALUES (@theme_id, '款号管理·主题', 'product_theme', '款号档案');

SET @last_option = (SELECT COALESCE(MAX(id), 0) FROM dict_data);
INSERT INTO dict_data (id, dict_id, data_value, data_label, sort_order)
SELECT @last_option + ROW_NUMBER() OVER (ORDER BY t.theme_key), @theme_id, t.theme_key, t.theme_key, 0
FROM (SELECT DISTINCT TRIM(theme) AS theme_key FROM product_item
      WHERE deleted = 0 AND theme IS NOT NULL AND TRIM(theme) <> '') t;
