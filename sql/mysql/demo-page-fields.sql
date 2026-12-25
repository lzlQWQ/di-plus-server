-- 仅用于开发演示库。在 V20261225.03 及品牌、订单计划、仓储示例之后执行。
-- 只初始化从未发布的空布局。示例值仅随本次初始化写入，重复执行不会覆盖用户修改或清空的值。
-- 不修改原始订单、库存、角色和授权。线上库不应运行此文件。
START TRANSACTION;

UPDATE support_page_design
SET revision=1,layout_text='{"fields":[{"code":"ext_860725000000800","name":"品牌定位","kind":"TEXT","anchor":"record","searchable":true,"inList":true,"active":true}],"actions":[]}'
WHERE resource_code='productBrand' AND revision=0 AND JSON_LENGTH(layout_text,'$.fields')=0 AND JSON_LENGTH(layout_text,'$.actions')=0;
SET @seed_layout=ROW_COUNT();
INSERT INTO support_page_value(id,resource_code,record_id,field_code,position_no,stored_value,update_by)
SELECT 860725000000820+ROW_NUMBER() OVER(ORDER BY t.id),'productBrand',t.id,'ext_860725000000800',0,src.sample_value,1
FROM product_brand t JOIN (SELECT 'DEMO-B1' AS no_key,'轻户外' AS sample_value UNION ALL SELECT 'DEMO-B2' AS no_key,'联合设计' AS sample_value) src ON src.no_key=t.code
WHERE @seed_layout=1 AND t.deleted=0;

UPDATE support_page_design
SET revision=1,layout_text='{"fields":[{"code":"ext_860725000000801","name":"订单跟进组","kind":"TEXT","anchor":"record","searchable":true,"inList":true,"active":true}],"actions":[]}'
WHERE resource_code='productionOrder' AND revision=0 AND JSON_LENGTH(layout_text,'$.fields')=0 AND JSON_LENGTH(layout_text,'$.actions')=0;
SET @seed_layout=ROW_COUNT();
INSERT INTO support_page_value(id,resource_code,record_id,field_code,position_no,stored_value,update_by)
SELECT 860725000000830+ROW_NUMBER() OVER(ORDER BY t.id),'productionOrder',t.id,'ext_860725000000801',0,src.sample_value,1
FROM trade_order t JOIN (SELECT 'DEMO-MO-PLAN' AS no_key,'华东一组' AS sample_value UNION ALL SELECT 'DEMO-MO-PO' AS no_key,'海外二组' AS sample_value UNION ALL SELECT 'DEMO-MO-01' AS no_key,'国内一组' AS sample_value) src ON src.no_key=t.order_no
WHERE @seed_layout=1 AND t.deleted=0 AND t.kind='PRODUCTION_ORDER';

UPDATE support_page_design
SET revision=1,layout_text='{"fields":[{"code":"ext_860725000000802","name":"入库复核区","kind":"TEXT","anchor":"record","searchable":true,"inList":true,"active":true}],"actions":[]}'
WHERE resource_code='supplyInbound' AND revision=0 AND JSON_LENGTH(layout_text,'$.fields')=0 AND JSON_LENGTH(layout_text,'$.actions')=0;
SET @seed_layout=ROW_COUNT();
INSERT INTO support_page_value(id,resource_code,record_id,field_code,position_no,stored_value,update_by)
SELECT 860725000000840+ROW_NUMBER() OVER(ORDER BY t.id),'supplyInbound',t.id,'ext_860725000000802',0,src.sample_value,1
FROM supply_record t JOIN (SELECT 'DEMO-WMS-IN-01' AS no_key,'东区复核' AS sample_value UNION ALL SELECT 'DEMO-WMS-IN-02' AS no_key,'西区复核' AS sample_value) src ON src.no_key=t.number
WHERE @seed_layout=1 AND t.deleted=0 AND t.kind='Inbound';
COMMIT;
