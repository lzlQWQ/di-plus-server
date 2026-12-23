-- 保留款号现有单位的 ID、键及启停状态。先按键和标签排除企业已维护的单位。
SET @unit_id = (SELECT id FROM dict WHERE dict_code='product_unit' AND deleted=0);
UPDATE dict SET dict_name='计量单位',remark='款号及面辅料共用' WHERE id=@unit_id AND dict_name='款号管理·计量单位';
SET @data_id = (SELECT COALESCE(MAX(id),0) FROM dict_data);
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '米', '米', 100 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='米' OR data_label='米'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '码', '码', 99 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='码' OR data_label='码'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '厘米', '厘米', 98 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='厘米' OR data_label='厘米'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '毫米', '毫米', 97 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='毫米' OR data_label='毫米'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '英寸', '英寸', 96 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='英寸' OR data_label='英寸'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '公斤', '公斤', 95 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='公斤' OR data_label='公斤'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '克', '克', 94 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='克' OR data_label='克'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '斤', '斤', 93 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='斤' OR data_label='斤'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '个', '个', 92 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='个' OR data_label='个'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '件', '件', 91 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='件' OR data_label='件'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '条', '条', 90 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='条' OR data_label='条'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '粒', '粒', 89 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='粒' OR data_label='粒'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '套', '套', 88 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='套' OR data_label='套'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '双', '双', 87 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='双' OR data_label='双'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '对', '对', 86 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='对' OR data_label='对'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '包', '包', 85 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='包' OR data_label='包'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '卷', '卷', 84 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='卷' OR data_label='卷'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '箱', '箱', 83 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='箱' OR data_label='箱'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '平方米', '平方米', 82 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='平方米' OR data_label='平方米'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '打', '打', 81 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='打' OR data_label='打'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '张', '张', 80 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='张' OR data_label='张'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '只', '只', 79 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='只' OR data_label='只'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '根', '根', 78 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='根' OR data_label='根'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @unit_id, '盒', '盒', 77 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@unit_id AND deleted=0 AND (data_value='盒' OR data_label='盒'));

SET @kind_id = (SELECT COALESCE(MAX(id),0) FROM dict);
SET @kind_id = @kind_id + 1;
INSERT INTO dict (id,dict_name,dict_code,remark) VALUES (@kind_id,'物料类型','material_kind','物料分类');
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '面料', '面料', 100 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='面料' OR data_label='面料'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '车缝辅料', '车缝辅料', 99 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='车缝辅料' OR data_label='车缝辅料'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '包装辅料', '包装辅料', 98 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='包装辅料' OR data_label='包装辅料'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '纱线', '纱线', 97 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='纱线' OR data_label='纱线'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '易耗品', '易耗品', 96 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='易耗品' OR data_label='易耗品'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '纸箱', '纸箱', 95 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='纸箱' OR data_label='纸箱'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '工具', '工具', 94 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='工具' OR data_label='工具'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '线仓', '线仓', 93 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='线仓' OR data_label='线仓'));
SET @data_id = @data_id + 1;
INSERT INTO dict_data (id,dict_id,data_value,data_label,sort_order)
SELECT @data_id, @kind_id, '二次工艺', '二次工艺', 92 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM dict_data WHERE dict_id=@kind_id AND deleted=0 AND (data_value='二次工艺' OR data_label='二次工艺'));

-- 新库与升级库都提供可直接建档的默认规则，可在编码规则中修改。
SET @rule_id = (SELECT COALESCE(MAX(id),0) FROM material_rule);
SET @rule_id = @rule_id + 1;
INSERT INTO material_rule (id,name,prefix,digits,start_number,create_time) VALUES (@rule_id,'物料默认流水','WL',6,1,CURRENT_TIMESTAMP);
