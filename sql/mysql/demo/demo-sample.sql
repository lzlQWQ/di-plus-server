-- 样衣全链路示例，仅供独立开发/验收库，先执行 .08、.09 和 demo.sql。
-- 复用固定演示档案。权限不变，不产生对外付款或通知。请使用遇错停止的客户端。
START TRANSACTION;
-- 演示账号禁用，仅用作审计建档人。选择隔离库启用的员工，便于复核关联、编辑和审批。
SET @sample_user=860723000000030;
SET @sample_worker=(SELECT MIN(id) FROM `user` WHERE disabled_flag=0 AND deleted=0 AND real_name IS NOT NULL AND real_name!='');
SET @sample_dept=860723000000011;
SET @sample_style=860723000000300;
SET @sample_customer=860724000002030;
SET @sample_node=(SELECT MIN(v.id) FROM dict_data v INNER JOIN dict d ON d.id=v.dict_id
  WHERE d.dict_code='sample_node' AND d.deleted=0 AND v.data_value='1' AND v.deleted=0);
-- 本脚本不重写已有演示单；首次创建八类单据，保留两色两码供多选测试。
SET @sample_seed=(SELECT COUNT(*) FROM sample_document WHERE number LIKE 'DEMO-SAMPLE-%');
INSERT INTO sample_document(id,number,kind,status,department_id,biz_date,style_id,customer_id,labor_cost,other_cost,profit_rate,due_date,
  sample_type,source_id,employee_id,biz_result,remark,amount,create_by,create_time)
SELECT n,CONCAT('DEMO-SAMPLE-',UPPER(k)),k,st,@sample_dept,CURRENT_DATE,
  IF(k IN ('quote','order'),@sample_style,NULL),IF(k IN ('quote','order'),@sample_customer,NULL),
  IF(k='quote',20,NULL),IF(k='quote',5,NULL),IF(k='quote',10,NULL),
  IF(k IN ('loan','order'),CURRENT_DATE+INTERVAL 14 DAY,NULL),IF(k='order','初样',NULL),
  IF(k IN ('schedule','review','loan','progress','capacity'),860725300000002,NULL),
  IF(k IN ('review','loan','wage'),@sample_worker,NULL),IF(k='review','返修',NULL),
  '演示 · 秋冬工装夹克',CASE k WHEN 'quote' THEN 91.85 WHEN 'wage' THEN 120 END,@sample_user,NOW()
FROM (
  SELECT 860725300000001 AS n,'quote' AS k,'DRAFT' AS st
  UNION ALL SELECT 860725300000002,'order','APPROVED'
  UNION ALL SELECT 860725300000003,'schedule','DRAFT'
  UNION ALL SELECT 860725300000004,'review','DRAFT'
  UNION ALL SELECT 860725300000005,'loan','APPROVED'
  UNION ALL SELECT 860725300000006,'progress','DRAFT'
  UNION ALL SELECT 860725300000007,'capacity','DRAFT'
  UNION ALL SELECT 860725300000008,'wage','DRAFT'
) AS src
WHERE @sample_seed=0 AND @sample_node IS NOT NULL AND @sample_worker IS NOT NULL
  AND EXISTS(SELECT 1 FROM product_item WHERE id=@sample_style AND code='DEMO-KH-01' AND deleted=0)
  AND EXISTS(SELECT 1 FROM material_item WHERE id=860723000000220 AND code='DEMO-ML-01' AND deleted=0)
  AND EXISTS(SELECT 1 FROM customer_archive WHERE id=@sample_customer AND code='DEMO-CU-01' AND deleted=0)
  AND EXISTS(SELECT 1 FROM `user` WHERE id=@sample_user AND real_name='DEMO设计员' AND deleted=0);
SET @sample_new=ROW_COUNT();
INSERT INTO sample_line(id,document_id,biz_seq,material_id,spec,quantity,price,color,biz_size,employee_id,node_id,start_date,end_date,
  part,issue,suggestion,progress,hours,source_id,work_name,line_amount,create_by,create_time)
SELECT 860725300000100+i,860725300000000+parent,pos,IF(parent=1,860723000000220,NULL),IF(parent=1,'150cm',NULL),
  qty,CASE parent WHEN 1 THEN 30 WHEN 8 THEN 40 END,c,s,IF(parent IN (3,6,7),@sample_worker,NULL),IF(parent IN (3,6),@sample_node,NULL),
  IF(parent=3,CURRENT_DATE,NULL),IF(parent=3,CURRENT_DATE+INTERVAL 2 DAY,NULL),IF(parent=4,'袖口',NULL),IF(parent=4,'袖口偏紧',NULL),
  IF(parent=4,'放宽 1 cm',NULL),IF(parent=6,70,NULL),IF(parent=7,6,NULL),IF(parent=8,860725300000002,NULL),
  IF(parent=8,'样衣车缝',NULL),CASE parent WHEN 1 THEN 58.5 WHEN 8 THEN 120 END,@sample_user,NOW()
FROM (
  SELECT 1 AS i,1 AS parent,1 AS pos,1.95 AS qty,NULL AS c,NULL AS s
  UNION ALL SELECT 2,2,1,3,'藏青','M'
  UNION ALL SELECT 3,2,2,2,'焦糖','S'
  UNION ALL SELECT 4,3,1,5,NULL,NULL
  UNION ALL SELECT 5,4,1,NULL,NULL,NULL
  UNION ALL SELECT 6,5,1,1,'藏青','M'
  UNION ALL SELECT 7,6,1,3,NULL,NULL
  UNION ALL SELECT 8,7,1,3,NULL,NULL
  UNION ALL SELECT 9,8,1,3,NULL,NULL
) AS src WHERE @sample_new=8;
COMMIT;
SELECT kind,status,number FROM sample_document WHERE number LIKE 'DEMO-SAMPLE-%' ORDER BY id;
