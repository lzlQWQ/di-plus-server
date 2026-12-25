-- 仅限开发演示库。依赖 V20261225.04、demo.sql 和 demo-page-fields.sql。
-- 只接续首版演示布局，不修改自定义布局、角色、单据正文或审核状态。
START TRANSACTION;
UPDATE support_page_design
SET revision=2,layout_text=JSON_ARRAY_APPEND(layout_text,
    '$.fields',JSON_OBJECT('code','ext_860725000000851','name','包装方式','kind','TEXT','anchor','rows.poRows',
        'active',true,'searchable',true,'inList',false),
    '$.fields',JSON_OBJECT('code','ext_860725000000852','name','每码余量','kind','NUMBER','anchor','rows.lines',
        'active',true,'searchable',true,'inList',false))
WHERE resource_code='productionOrder' AND revision=1 AND JSON_LENGTH(layout_text,'$.fields')=1
  AND JSON_UNQUOTE(JSON_EXTRACT(layout_text,'$.fields[0].code'))='ext_860725000000801'
  AND EXISTS (SELECT 1 FROM trade_order WHERE id=860724000002100 AND order_no='DEMO-MO-PO'
      AND kind='PRODUCTION_ORDER' AND deleted=0);
SET @seed_detail_columns=ROW_COUNT();

INSERT INTO support_page_value(id,resource_code,record_id,row_id,field_code,position_no,stored_value,update_by)
SELECT 860725000000860 + n + ROW_NUMBER() OVER (PARTITION BY n ORDER BY l.id),
       'productionOrder',l.order_id,l.id,IF(n=0,'ext_860725000000851','ext_860725000000852'),0,
       IF(n=0,IF(l.po='海外','整箱','独立包装'),IF(l.size_name='S','0','0.00000011')),1
FROM trade_order_line l CROSS JOIN (SELECT 0 AS n UNION ALL SELECT 10 AS n) fields
WHERE @seed_detail_columns=1 AND l.order_id=860724000002100 AND l.id BETWEEN 860724000002101 AND 860724000002106;
COMMIT;
